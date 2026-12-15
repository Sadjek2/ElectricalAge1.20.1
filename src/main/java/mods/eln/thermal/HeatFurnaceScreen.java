package mods.eln.thermal;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * Client GUI screen for {@link HeatFurnaceMenu}.
 */
public class HeatFurnaceScreen extends AbstractContainerScreen<HeatFurnaceMenu> {
    private static final int GUI_WIDTH = 176;
    private static final int GUI_HEIGHT = 190;

    private Button takeFuelButton;
    private Button externalCtrlButton;
    private Button minusButton;
    private Button plusButton;

    public HeatFurnaceScreen(HeatFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = GUI_WIDTH;
        this.imageHeight = GUI_HEIGHT;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 96;
    }

    @Override
    protected void init() {
        super.init();

        takeFuelButton = addRenderableWidget(Button.builder(
                        Component.empty(),
                        btn -> HeatFurnaceNetwork.getChannel().sendToServer(
                                new UpdateHeatFurnacePacket(menu.getBlockPos(), UpdateHeatFurnacePacket.Action.TOGGLE_TAKE_FUEL, 0.0)
                        ))
                .bounds(leftPos + 8, topPos + 72, 76, 18)
                .build());

        externalCtrlButton = addRenderableWidget(Button.builder(
                        Component.empty(),
                        btn -> HeatFurnaceNetwork.getChannel().sendToServer(
                                new UpdateHeatFurnacePacket(menu.getBlockPos(), UpdateHeatFurnacePacket.Action.TOGGLE_CONTROL_EXTERNAL, 0.0)
                        ))
                .bounds(leftPos + 92, topPos + 72, 76, 18)
                .build());

        minusButton = addRenderableWidget(Button.builder(
                        Component.literal("-"),
                        btn -> adjustControl(-1))
                .bounds(leftPos + 124, topPos + 48, 20, 18)
                .build());

        plusButton = addRenderableWidget(Button.builder(
                        Component.literal("+"),
                        btn -> adjustControl(+1))
                .bounds(leftPos + 148, topPos + 48, 20, 18)
                .build());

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
        ElnGuiTheme theme = ElnGuiTheme.FURNACE_IRON;
        int x = leftPos;
        int y = topPos;

        ElnGuiWidgets.drawThemedPanel(graphics, x, y, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawInventorySeparator(graphics, x, y, imageWidth, 93, theme);

        // 4 upgrade/fuel slot wells (accented fuel slot + upgrade bays)
        ElnGuiWidgets.drawAccentSlot(graphics, x + 26, y + 22, theme);
        ElnGuiWidgets.drawThemedSlot(graphics, x + 62, y + 22, theme);
        ElnGuiWidgets.drawThemedSlot(graphics, x + 98, y + 22, theme);
        ElnGuiWidgets.drawThemedSlot(graphics, x + 134, y + 22, theme);

        // Player inventory slots
        ElnGuiWidgets.drawThemedPlayerInventorySlots(graphics, x, y, 108, 166, theme);

        // Recessed telemetry bay + calibrated ember fuel bar
        ElnGuiWidgets.drawRecessedDisplay(graphics, x + 6, y + 48, 114, 22, theme);
        ElnGuiWidgets.drawThemedHorizontalGauge(graphics, x + 8, y + 41, 110, 6, menu.getFuelPct() / 100.0, 0xFFE86A17, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.FURNACE_IRON;
        graphics.drawString(font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);
        graphics.drawString(font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, theme.labelColor, false);

        String telemetry = String.format(
                Locale.ROOT,
                "T:%.0fC %d/%dW",
                menu.getTemperatureAbsC(),
                menu.getPowerW(),
                menu.getNominalPowerW()
        );
        graphics.drawString(font, telemetry, 8, 50, theme.readoutColor, false);

        String modeLine;
        if (menu.isControlExternal()) {
            modeLine = String.format(Locale.ROOT, "Ext 0-5V (%d%%)", menu.getGainPct());
        } else if (menu.hasRegulator()) {
            modeLine = String.format(Locale.ROOT, "Set:%dC (%d%%)", menu.getTargetTempAbsC(), menu.getGainPct());
        } else {
            modeLine = String.format(Locale.ROOT, "Manual (%d%%)", menu.getGainPct());
        }
        graphics.drawString(font, modeLine, 8, 60, theme.labelColor, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
