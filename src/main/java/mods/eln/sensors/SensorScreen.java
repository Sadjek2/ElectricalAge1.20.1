package mods.eln.sensors;

import mods.eln.ElnMod;
import mods.eln.client.screen.ElnInstrumentWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for configurable electrical and thermal sensors.
 */
public class SensorScreen extends AbstractContainerScreen<SensorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ElnMod.MOD_ID, "textures/gui/sensor.png");
    private EditBox lowBox;
    private EditBox highBox;
    private AbstractButton modeBtn1;
    private AbstractButton modeBtn2;
    private AbstractButton modeBtn3;
    private AbstractButton dirBtn;
    private boolean boxesInitialized = false;

    public SensorScreen(SensorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 148;
        this.titleLabelX = 11;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        SensorVariant variant = menu.getVariant();
        boolean isElectricalFull = variant == SensorVariant.ELECTRICAL_SENSOR;
        boolean isThermalFull = variant == SensorVariant.THERMAL_SENSOR;

        if (isElectricalFull) {
            modeBtn1 = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 10, topPos + 20, 50, 18,
                    Component.translatable("gui.eln.sensor.voltage"),
                    () -> sendMode(ElectricalSensorCore.Mode.VOLTAGE.ordinal())));
            modeBtn2 = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 63, topPos + 20, 50, 18,
                    Component.translatable("gui.eln.sensor.current"),
                    () -> sendMode(ElectricalSensorCore.Mode.CURRENT.ordinal())));
            modeBtn3 = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 116, topPos + 20, 50, 18,
                    Component.translatable("gui.eln.sensor.power"),
                    () -> sendMode(ElectricalSensorCore.Mode.POWER.ordinal())));

            dirBtn = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 10, topPos + 42, 156, 18,
                    Component.literal("<=>"),
                    () -> SensorNetwork.getChannel().sendToServer(UpdateSensorPacket.cycleDirection(menu.getBlockPos()))));
        } else if (isThermalFull) {
            modeBtn1 = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 10, topPos + 20, 76, 18,
                    Component.translatable("gui.eln.sensor.temperature"),
                    () -> sendMode(ThermalSensorCore.Mode.TEMPERATURE.ordinal())));
            modeBtn2 = addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                    leftPos + 90, topPos + 20, 76, 18,
                    Component.translatable("gui.eln.sensor.power"),
                    () -> sendMode(ThermalSensorCore.Mode.POWER.ordinal())));
        }

        int rangeY = variant.isSinglePortOnly() ? topPos + 32 : topPos + 66;

        lowBox = addRenderableWidget(new EditBox(this.font, leftPos + 54, rangeY, 54, 16, Component.literal("Low")));
        lowBox.setMaxLength(10);
        lowBox.setValue(formatNum(menu.getLowValue()));

        highBox = addRenderableWidget(new EditBox(this.font, leftPos + 54, rangeY + 20, 54, 16, Component.literal("High")));
        highBox.setMaxLength(10);
        highBox.setValue(formatNum(menu.getHighValue()));

        addRenderableWidget(new ElnInstrumentWidgets.BrassStepButton(
                leftPos + 114, rangeY + 8, 52, 20,
                Component.translatable("gui.eln.sensor.apply"),
                this::sendRange));

        boxesInitialized = false;
    }

    private void sendMode(int ordinal) {
        SensorNetwork.getChannel().sendToServer(UpdateSensorPacket.setMode(menu.getBlockPos(), ordinal));
    }

    private void sendRange() {
        try {
            double low = Double.parseDouble(lowBox.getValue().trim().replace(',', '.'));
            double high = Double.parseDouble(highBox.getValue().trim().replace(',', '.'));
            if (Double.isFinite(low) && Double.isFinite(high)) {
                SensorNetwork.getChannel().sendToServer(UpdateSensorPacket.setRange(menu.getBlockPos(), low, high));
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private static String formatNum(float val) {
        return String.format(Locale.ROOT, "%.2f", val);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!boxesInitialized && !lowBox.isFocused() && !highBox.isFocused()) {
            lowBox.setValue(formatNum(menu.getLowValue()));
            highBox.setValue(formatNum(menu.getHighValue()));
            boxesInitialized = true;
        }
        SensorVariant variant = menu.getVariant();
        int mode = menu.getModeOrdinal();
        if (variant == SensorVariant.ELECTRICAL_SENSOR) {
            if (modeBtn1 != null) modeBtn1.active = mode != ElectricalSensorCore.Mode.VOLTAGE.ordinal();
            if (modeBtn2 != null) modeBtn2.active = mode != ElectricalSensorCore.Mode.CURRENT.ordinal();
            if (modeBtn3 != null) modeBtn3.active = mode != ElectricalSensorCore.Mode.POWER.ordinal();
            if (dirBtn != null) {
                ElectricalSensorCore.DirectionMode[] dirs = ElectricalSensorCore.DirectionMode.values();
                int d = menu.getDirectionOrdinal();
                ElectricalSensorCore.DirectionMode dm = (d >= 0 && d < dirs.length)
                        ? dirs[d]
                        : ElectricalSensorCore.DirectionMode.BOTH;
                String label = switch (dm) {
                    case BOTH -> "<=> (Both)";
                    case A_TO_B -> "=> (L -> R)";
                    case B_TO_A -> "<= (R -> L)";
                };
                dirBtn.setMessage(Component.literal(label));
            }
        } else if (variant == SensorVariant.THERMAL_SENSOR) {
            if (modeBtn1 != null) modeBtn1.active = mode != ThermalSensorCore.Mode.TEMPERATURE.ordinal();
            if (modeBtn2 != null) modeBtn2.active = mode != ThermalSensorCore.Mode.POWER.ordinal();
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Live semicircular 0..5V analog output dial on bottom-right
        ElnInstrumentWidgets.drawAnalogDial(g, leftPos + 150, topPos + 134, 14, menu.getOutputVoltage() / 5.0, 0.90);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x2C3838, false);

        SensorVariant variant = menu.getVariant();
        int rangeY = variant.isSinglePortOnly() ? 36 : 70;
        g.drawString(this.font, Component.translatable("gui.eln.sensor.low"), 10, rangeY, 0x323A3C, false);
        g.drawString(this.font, Component.translatable("gui.eln.sensor.high"), 10, rangeY + 20, 0x323A3C, false);

        String unit = resolveUnit(variant, menu.getModeOrdinal());
        String measuredLine = String.format(Locale.ROOT, "%.1f%s -> %.2fV",
                menu.getMeasuredValue(), unit, menu.getOutputVoltage());
        g.drawString(this.font, measuredLine, 12, 124, 0x1E5288, false);
    }

    private static String resolveUnit(SensorVariant variant, int modeOrd) {
        if (variant.kind() == SensorVariant.Kind.THERMAL) {
            return (!variant.isSinglePortOnly() && modeOrd == ThermalSensorCore.Mode.POWER.ordinal()) ? "W" : "C";
        }
        if (variant.isSinglePortOnly() || modeOrd == ElectricalSensorCore.Mode.VOLTAGE.ordinal()) {
            return "V";
        }
        return modeOrd == ElectricalSensorCore.Mode.CURRENT.ordinal() ? "A" : "W";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
