package mods.eln.thermal;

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
        int x = leftPos;
        int y = topPos;

        // Clean dark panel background matching other ELN screens
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, 0xFFD8D8D8);

        // Draw 4 upgrade/fuel slot backgrounds
        drawSlotBg(graphics, x + 25, y + 21);
        drawSlotBg(graphics, x + 61, y + 21);
        drawSlotBg(graphics, x + 97, y + 21);
        drawSlotBg(graphics, x + 133, y + 21);

        // Draw player inventory slot backgrounds
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBg(graphics, x + 7 + col * 18, y + 107 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBg(graphics, x + 7 + col * 18, y + 165);
        }

        // Fuel progress bar below slots
        int barX = x + 8;
        int barY = y + 43;
        int barW = 110;
        graphics.fill(barX, barY, barX + barW, barY + 4, 0xFF555555);
        int fillW = (int) Math.round(barW * (menu.getFuelPct() / 100.0));
        if (fillW > 0) {
            graphics.fill(barX, barY, barX + fillW, barY + 4, 0xFFE86A17);
        }
    }

    private void drawSlotBg(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF373737);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);

        String telemetry = String.format(
                Locale.ROOT,
                "T: %.1f C  P: %d/%d W",
                menu.getTemperatureAbsC(),
                menu.getPowerW(),
                menu.getNominalPowerW()
        );
        graphics.drawString(font, telemetry, 8, 50, 0x303030, false);

        String modeLine;
        if (menu.isControlExternal()) {
            modeLine = String.format(Locale.ROOT, "Ext 0-5V | Gain: %d%%", menu.getGainPct());
        } else if (menu.hasRegulator()) {
            modeLine = String.format(Locale.ROOT, "Target: %d C | %d%%", menu.getTargetTempAbsC(), menu.getGainPct());
        } else {
            modeLine = String.format(Locale.ROOT, "Manual | Gain: %d%%", menu.getGainPct());
        }
        graphics.drawString(font, modeLine, 8, 60, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
