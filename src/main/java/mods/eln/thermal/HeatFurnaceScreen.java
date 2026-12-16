package mods.eln.thermal;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Client GUI screen for {@link HeatFurnaceMenu}.
 */
public class HeatFurnaceScreen extends AbstractContainerScreen<HeatFurnaceMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/heat_furnace.png");
    private static final int GUI_WIDTH = 176;
    private static final int GUI_HEIGHT = 190;

    private AbstractButton takeFuelButton;
    private AbstractButton externalCtrlButton;
    private AbstractButton minusButton;
    private AbstractButton plusButton;

    public HeatFurnaceScreen(HeatFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = GUI_WIDTH;
        this.imageHeight = GUI_HEIGHT;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
        this.inventoryLabelX = 10;
        this.inventoryLabelY = 99;
    }

    @Override
    protected void init() {
        super.init();

        takeFuelButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 6, topPos + 71, 80, 17,
                Component.empty(),
                menu::isTakeFuel,
                () -> HeatFurnaceNetwork.getChannel().sendToServer(
                        new UpdateHeatFurnacePacket(menu.getBlockPos(), UpdateHeatFurnacePacket.Action.TOGGLE_TAKE_FUEL, 0.0)
                )
        ));

        externalCtrlButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 90, topPos + 71, 80, 17,
                Component.empty(),
                menu::isControlExternal,
                () -> HeatFurnaceNetwork.getChannel().sendToServer(
                        new UpdateHeatFurnacePacket(menu.getBlockPos(), UpdateHeatFurnacePacket.Action.TOGGLE_CONTROL_EXTERNAL, 0.0)
                )
        ));

        minusButton = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 91, topPos + 49, 16, 17,
                Component.literal("-"),
                () -> adjustControl(-1)
        ));

        plusButton = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 109, topPos + 49, 16, 17,
                Component.literal("+"),
                () -> adjustControl(+1)
        ));

        refreshButtonStates();
    }

    private void adjustControl(int direction) {
        if (menu.isControlExternal()) {
            return;
        }
        if (menu.hasRegulator()) {
            double currentRel = menu.getTargetTempAbsC() - 20.0;
            double nextRel = Math.max(
                    HeatFurnaceCore.MIN_TARGET_TEMP_REL_C,
                    Math.min(HeatFurnaceCore.MAX_TARGET_TEMP_REL_C, currentRel + direction * 25.0)
            );
            HeatFurnaceNetwork.getChannel().sendToServer(
                    new UpdateHeatFurnacePacket(menu.getBlockPos(), UpdateHeatFurnacePacket.Action.SET_TARGET_TEMP_REL, nextRel)
            );
        } else {
            double nextGain = Math.max(
                    HeatFurnaceCore.GAIN_MIN,
                    Math.min(HeatFurnaceCore.GAIN_MAX, (menu.getGainPct() / 100.0) + direction * 0.1)
            );
            HeatFurnaceNetwork.getChannel().sendToServer(
                    new UpdateHeatFurnacePacket(menu.getBlockPos(), UpdateHeatFurnacePacket.Action.SET_GAIN, nextGain)
            );
        }
    }

    private void refreshButtonStates() {
        takeFuelButton.setMessage(Component.translatable(
                menu.isTakeFuel() ? "gui.eln.heat_furnace.fuel_on" : "gui.eln.heat_furnace.fuel_off"
        ));
        externalCtrlButton.setMessage(Component.translatable(
                menu.isControlExternal() ? "gui.eln.heat_furnace.ctrl_ext" : "gui.eln.heat_furnace.ctrl_local"
        ));
        boolean localAdjustable = !menu.isControlExternal();
        minusButton.active = localAdjustable;
        plusButton.active = localAdjustable;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtonStates();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        // Pixel-art furnace flame fills bottom-up according to remaining fuel
        int fuelPct = menu.getFuelPct();
        if (fuelPct > 0) {
            int flameH = Math.max(1, (int) Math.round(14.0 * (fuelPct / 100.0)));
            int offset = 14 - flameH;
            graphics.blit(TEXTURE, leftPos + 9, topPos + 23 + offset, 176, offset, 14, flameH);
        }

        // Concept 1: Live semicircular analog thermometer dial (20..800 °C)
        double tempFrac = (menu.getTemperatureAbsC() - 20.0) / 780.0;
        ElnInstrumentWidgets.drawAnalogDial(graphics, leftPos + 148, topPos + 65, 16, tempFrac, 0.72);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, this.title, this.titleLabelX, this.titleLabelY, 0x3B342E, false);
        graphics.drawString(font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFF3E4CE, true);

        String powerLine = String.format(Locale.ROOT, "%d/%d W", menu.getPowerW(), menu.getNominalPowerW());
        graphics.drawString(font, powerLine, 10, 50, 0x9C3D12, false);

        String modeLine;
        if (menu.isControlExternal()) {
            modeLine = String.format(Locale.ROOT, "Ext (%d%%)", menu.getGainPct());
        } else if (menu.hasRegulator()) {
            modeLine = String.format(Locale.ROOT, "Set:%dC", menu.getTargetTempAbsC());
        } else {
            modeLine = String.format(Locale.ROOT, "Man:%d%%", menu.getGainPct());
        }
        graphics.drawString(font, modeLine, 10, 59, 0x3E3731, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
