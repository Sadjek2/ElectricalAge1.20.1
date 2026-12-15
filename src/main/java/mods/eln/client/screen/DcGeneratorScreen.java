package mods.eln.client.screen;

import mods.eln.ElnMod;
import mods.eln.menu.DcGeneratorMenu;
import mods.eln.network.ElnNetwork;
import mods.eln.network.UpdateDcGeneratorPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * GUI screen for the configurable DC Generator (inspired by 1.7.10 {@code ElectricalSourceGui}).
 */
public class DcGeneratorScreen extends AbstractContainerScreen<DcGeneratorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/dc_generator.png");
    private static final int DIAL_CX = 154;
    private static final int DIAL_CY = 86;
    private static final int DIAL_R = 14;

    private EditBox voltageInput;
    private AbstractButton toggleButton;
    private double lastSyncedVoltage = -1.0;

    public DcGeneratorScreen(DcGeneratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 110;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();

        voltageInput = addRenderableWidget(new EditBox(
                this.font,
                leftPos + 12,
                topPos + 22,
                64,
                17,
                Component.translatable("gui.eln.dc_generator.voltage_input")
        ));
        voltageInput.setMaxLength(8);
        lastSyncedVoltage = menu.getConfiguredVoltage();
        voltageInput.setValue(String.format(Locale.ROOT, "%.1f", lastSyncedVoltage));

        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 80, topPos + 22, 62, 17,
                Component.translatable("gui.eln.apply"),
                this::applyVoltageFromInput
        ));

        // Quick voltage presets
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 12, topPos + 43, 40, 16,
                Component.literal("12V"),
                () -> sendUpdate(12.0, menu.isPowered())
        ));
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 56, topPos + 43, 40, 16,
                Component.literal("50V"),
                () -> sendUpdate(50.0, menu.isPowered())
        ));
        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 100, topPos + 43, 42, 16,
                Component.literal("200V"),
                () -> sendUpdate(200.0, menu.isPowered())
        ));

        toggleButton = addRenderableWidget(new ElnInstrumentWidgets.ToggleSwitchButton(
                leftPos + 12, topPos + 64, 54, 18,
                getToggleText(),
                menu::isPowered,
                () -> sendUpdate(menu.getConfiguredVoltage(), !menu.isPowered())
        ));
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
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        double voltFrac = menu.getVoltage() / Math.max(1.0, menu.getConfiguredVoltage());
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + DIAL_CX, topPos + DIAL_CY, DIAL_R, voltFrac, 0.90);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x32382E, false);

        String outLine = String.format(Locale.ROOT, "%.1fV %.1fA", menu.getVoltage(), menu.getCurrent());
        String pwrLine = String.format(Locale.ROOT, "%.0fW %.0fC", menu.getPower(), menu.getTemperature());
        g.drawString(this.font, outLine, 73, 68, 0x1E5288, false);
        g.drawString(this.font, pwrLine, 73, 81, 0x9C3D12, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);

        if (ElnGuiWidgets.isMouseOver(mouseX, mouseY, leftPos + DIAL_CX - DIAL_R, topPos + DIAL_CY - DIAL_R, DIAL_R * 2, DIAL_R + 4)) {
            ElnGuiWidgets.renderSimpleTooltip(g, this.font, mouseX, mouseY, List.of(
                    Component.translatable("gui.eln.voltage",
                            String.format(Locale.ROOT, "%.1f", menu.getVoltage()))
            ));
        }
    }
}
