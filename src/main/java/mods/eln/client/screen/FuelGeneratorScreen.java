package mods.eln.client.screen;

import mods.eln.menu.FuelGeneratorMenu;
import mods.eln.network.ElnNetwork;
import mods.eln.network.ToggleFuelGeneratorPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/**
 * GUI screen for the 50V / 200V Fuel Generator.
 */
public class FuelGeneratorScreen extends AbstractContainerScreen<FuelGeneratorMenu> {
    private static final int TANK_X = 14;
    private static final int TANK_Y = 18;
    private static final int BAR_W = 12;
    private static final int BAR_H = 54;

    private static final int VOLT_X = 136;
    private static final int POWER_X = 152;
    private static final int METER_Y = 18;

    private Button toggleButton;

    public FuelGeneratorScreen(FuelGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        this.toggleButton = addRenderableWidget(
                Button.builder(getToggleButtonText(), btn ->
                                ElnNetwork.getChannel().sendToServer(new ToggleFuelGeneratorPacket(menu.getBlockPos())))
                        .bounds(leftPos + 58, topPos + 18, 68, 18)
                        .build()
        );
    }

    private Component getToggleButtonText() {
        return Component.translatable(menu.isRunning() ? "gui.eln.state.on" : "gui.eln.state.off");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (toggleButton != null) {
            toggleButton.setMessage(getToggleButtonText());
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiWidgets.drawPanel(g, leftPos, topPos, imageWidth, imageHeight);
        ElnGuiWidgets.drawPlayerInventorySlots(g, leftPos, topPos);
        ElnGuiWidgets.drawSlot(g, leftPos + 34, topPos + 36);

        // Tank bar (gasoline gold)
        ElnGuiWidgets.drawVerticalBar(
                g,
                leftPos + TANK_X,
                topPos + TANK_Y,
                BAR_W,
                BAR_H,
                menu.getTankFraction(),
                0xFFE8C85A
        );

        // Voltage bar (cyan/blue)
        double voltFrac = menu.getVoltage() / menu.getMaxVoltage();
        ElnGuiWidgets.drawVerticalBar(
                g,
                leftPos + VOLT_X,
                topPos + METER_Y,
                BAR_W,
                BAR_H,
                voltFrac,
                0xFF38B6FF
        );

        // Power/load bar (green -> amber under high load)
        double powerFrac = menu.getPower() / menu.getNominalPower();
        int powerColor = powerFrac > 0.85 ? 0xFFFF9500 : 0xFF4CD964;
        ElnGuiWidgets.drawVerticalBar(
                g,
                leftPos + POWER_X,
                topPos + METER_Y,
                BAR_W,
                BAR_H,
                powerFrac,
                powerColor
        );
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);

        String voltLine = String.format(Locale.ROOT, "%.1f / %d V", menu.getVoltage(), menu.getMaxVoltage());
        String currLine = String.format(Locale.ROOT, "%.2f A", menu.getCurrent());
        String powerLine = String.format(Locale.ROOT, "%.0f / %d W", menu.getPower(), menu.getNominalPower());
        String tempLine = String.format(Locale.ROOT, "%.1f °C", menu.getTemperature());

        g.drawString(this.font, voltLine, 58, 40, 0x202020, false);
        g.drawString(this.font, currLine, 58, 50, 0x202020, false);
        g.drawString(this.font, powerLine, 58, 60, 0x202020, false);
        g.drawString(this.font, tempLine, 58, 70, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);

        if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + TANK_X, topPos + TANK_Y, BAR_W, BAR_H)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.fuel_tank",
                            String.format(Locale.ROOT, "%.1f", menu.getTankFraction() * 100.0))
            ));
        } else if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + VOLT_X, topPos + METER_Y, BAR_W, BAR_H)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.voltage",
                            String.format(Locale.ROOT, "%.1f", menu.getVoltage()))
            ));
        } else if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + POWER_X, topPos + METER_Y, BAR_W, BAR_H)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.power",
                            String.format(Locale.ROOT, "%.0f", menu.getPower()))
            ));
        }
    }
}
