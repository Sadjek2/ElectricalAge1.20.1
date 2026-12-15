package mods.eln.client.screen;

import mods.eln.menu.DcGeneratorMenu;
import mods.eln.network.ElnNetwork;
import mods.eln.network.UpdateDcGeneratorPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * GUI screen for the configurable DC Generator (inspired by 1.7.10 {@code ElectricalSourceGui}).
 */
public class DcGeneratorScreen extends AbstractContainerScreen<DcGeneratorMenu> {
    private static final int BAR_X = 152;
    private static final int BAR_Y = 20;
    private static final int BAR_W = 12;
    private static final int BAR_H = 74;

    private EditBox voltageInput;
    private Button toggleButton;
    private double lastSyncedVoltage = -1.0;

    public DcGeneratorScreen(DcGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 110;
    }

    @Override
    protected void init() {
        super.init();

        voltageInput = addRenderableWidget(new EditBox(
                this.font,
                leftPos + 12,
                topPos + 22,
                64,
                18,
                Component.translatable("gui.eln.dc_generator.voltage_input")
        ));
        voltageInput.setMaxLength(8);
        lastSyncedVoltage = menu.getConfiguredVoltage();
        voltageInput.setValue(String.format(Locale.ROOT, "%.1f", lastSyncedVoltage));

        addRenderableWidget(Button.builder(Component.translatable("gui.eln.apply"), btn -> applyVoltageFromInput())
                .bounds(leftPos + 80, topPos + 22, 62, 18)
                .build());

        // Quick voltage presets
        addRenderableWidget(Button.builder(Component.literal("12V"), btn -> sendUpdate(12.0, menu.isPowered()))
                .bounds(leftPos + 12, topPos + 44, 40, 16)
                .build());
        addRenderableWidget(Button.builder(Component.literal("50V"), btn -> sendUpdate(50.0, menu.isPowered()))
                .bounds(leftPos + 56, topPos + 44, 40, 16)
                .build());
        addRenderableWidget(Button.builder(Component.literal("200V"), btn -> sendUpdate(200.0, menu.isPowered()))
                .bounds(leftPos + 100, topPos + 44, 42, 16)
                .build());

        toggleButton = addRenderableWidget(Button.builder(getToggleText(), btn ->
                        sendUpdate(menu.getConfiguredVoltage(), !menu.isPowered()))
                .bounds(leftPos + 12, topPos + 64, 56, 18)
                .build());
    }

    private Component getToggleText() {
        return Component.translatable(menu.isPowered() ? "gui.eln.state.on" : "gui.eln.state.off");
    }

    private void applyVoltageFromInput() {
        try {
            double parsed = Double.parseDouble(voltageInput.getValue().trim().replace(',', '.'));
            double clamped = Math.max(0.0, Math.min(1000.0, parsed));
            sendUpdate(clamped, menu.isPowered());
        } catch (NumberFormatException ignored) {
        }
    }

    private void sendUpdate(double voltage, boolean powered) {
        ElnNetwork.getChannel().sendToServer(new UpdateDcGeneratorPacket(menu.getBlockPos(), voltage, powered));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (toggleButton != null) {
            toggleButton.setMessage(getToggleText());
        }
        double currentTarget = menu.getConfiguredVoltage();
        if (voltageInput != null && !voltageInput.isFocused() && Math.abs(currentTarget - lastSyncedVoltage) > 0.05) {
            lastSyncedVoltage = currentTarget;
            voltageInput.setValue(String.format(Locale.ROOT, "%.1f", currentTarget));
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (voltageInput != null && voltageInput.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                applyVoltageFromInput();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
            return voltageInput.keyPressed(keyCode, scanCode, modifiers) || true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.GENERATOR_BRASS;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 71, topPos + 63, 76, 26, theme);
        ElnGuiWidgets.drawStatusLed(g, leftPos + 14, topPos + 88, menu.isPowered(), 0xFF4CE07A, 0xFF4A2622);
        double voltFrac = menu.getVoltage() / Math.max(1.0, menu.getConfiguredVoltage());
        ElnGuiWidgets.drawThemedVerticalGauge(g, leftPos + BAR_X, topPos + BAR_Y, BAR_W, BAR_H, voltFrac, 0xFF38B6FF, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.GENERATOR_BRASS;
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, theme.titleColor, false);

        String outLine = String.format(Locale.ROOT, "%.1f V | %.2f A", menu.getVoltage(), menu.getCurrent());
        String pwrLine = String.format(Locale.ROOT, "%.0f W | %.1f °C", menu.getPower(), menu.getTemperature());
        g.drawString(this.font, outLine, 74, 66, theme.readoutColor, false);
        g.drawString(this.font, pwrLine, 74, 78, theme.mutedColor, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);

        if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + BAR_X, topPos + BAR_Y, BAR_W, BAR_H)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.voltage",
                            String.format(Locale.ROOT, "%.1f", menu.getVoltage()))
            ));
        }
    }
}
