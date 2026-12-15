package mods.eln.sensors;

import mods.eln.client.screen.ElnGuiTheme;
import mods.eln.client.screen.ElnGuiWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/**
 * GUI screen for configurable electrical and thermal sensors.
 */
public class SensorScreen extends AbstractContainerScreen<SensorMenu> {
    private EditBox lowBox;
    private EditBox highBox;
    private Button modeBtn1;
    private Button modeBtn2;
    private Button modeBtn3;
    private Button dirBtn;
    private boolean boxesInitialized = false;

    public SensorScreen(SensorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 148;
    }

    @Override
    protected void init() {
        super.init();
        SensorVariant variant = menu.getVariant();
        boolean isElectricalFull = variant == SensorVariant.ELECTRICAL_SENSOR;
        boolean isThermalFull = variant == SensorVariant.THERMAL_SENSOR;

        if (isElectricalFull) {
            modeBtn1 = addRenderableWidget(Button.builder(Component.translatable("gui.eln.sensor.voltage"),
                    b -> sendMode(ElectricalSensorCore.Mode.VOLTAGE.ordinal()))
                    .bounds(leftPos + 10, topPos + 20, 50, 18).build());
            modeBtn2 = addRenderableWidget(Button.builder(Component.translatable("gui.eln.sensor.current"),
                    b -> sendMode(ElectricalSensorCore.Mode.CURRENT.ordinal()))
                    .bounds(leftPos + 63, topPos + 20, 50, 18).build());
            modeBtn3 = addRenderableWidget(Button.builder(Component.translatable("gui.eln.sensor.power"),
                    b -> sendMode(ElectricalSensorCore.Mode.POWER.ordinal()))
                    .bounds(leftPos + 116, topPos + 20, 50, 18).build());

            dirBtn = addRenderableWidget(Button.builder(Component.literal("<=>"),
                    b -> SensorNetwork.getChannel().sendToServer(UpdateSensorPacket.cycleDirection(menu.getBlockPos())))
                    .bounds(leftPos + 10, topPos + 42, 156, 18).build());
        } else if (isThermalFull) {
            modeBtn1 = addRenderableWidget(Button.builder(Component.translatable("gui.eln.sensor.temperature"),
                    b -> sendMode(ThermalSensorCore.Mode.TEMPERATURE.ordinal()))
                    .bounds(leftPos + 10, topPos + 20, 76, 18).build());
            modeBtn2 = addRenderableWidget(Button.builder(Component.translatable("gui.eln.sensor.power"),
                    b -> sendMode(ThermalSensorCore.Mode.POWER.ordinal()))
                    .bounds(leftPos + 90, topPos + 20, 76, 18).build());
        }

        int rangeY = variant.isSinglePortOnly() ? topPos + 32 : topPos + 66;

        lowBox = addRenderableWidget(new EditBox(this.font, leftPos + 54, rangeY, 54, 16, Component.literal("Low")));
        lowBox.setMaxLength(10);
        lowBox.setValue(formatNum(menu.getLowValue()));

        highBox = addRenderableWidget(new EditBox(this.font, leftPos + 54, rangeY + 20, 54, 16, Component.literal("High")));
        highBox.setMaxLength(10);
        highBox.setValue(formatNum(menu.getHighValue()));

        addRenderableWidget(Button.builder(Component.translatable("gui.eln.sensor.apply"), b -> sendRange())
                .bounds(leftPos + 114, rangeY + 8, 52, 20).build());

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
        ElnGuiTheme theme = ElnGuiTheme.INSTRUMENT_LAB;
        ElnGuiWidgets.drawThemedPanel(g, leftPos, topPos, imageWidth, imageHeight, theme);
        ElnGuiWidgets.drawRecessedDisplay(g, leftPos + 8, topPos + 118, imageWidth - 16, 22, theme);
        ElnGuiWidgets.drawThemedHorizontalGauge(g, leftPos + 12, topPos + 133, imageWidth - 24, 5, menu.getOutputVoltage() / 5.0, theme.accent, theme);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ElnGuiTheme theme = ElnGuiTheme.INSTRUMENT_LAB;
        g.drawString(this.font, this.title, 8, 6, theme.titleColor, false);

        SensorVariant variant = menu.getVariant();
        int rangeY = variant.isSinglePortOnly() ? 36 : 70;
        g.drawString(this.font, Component.translatable("gui.eln.sensor.low"), 10, rangeY, theme.labelColor, false);
        g.drawString(this.font, Component.translatable("gui.eln.sensor.high"), 10, rangeY + 20, theme.labelColor, false);

        String unit = resolveUnit(variant, menu.getModeOrdinal());
        String measuredLine = String.format(Locale.ROOT, "%.2f %s -> %.2f V",
                menu.getMeasuredValue(), unit, menu.getOutputVoltage());
        g.drawString(this.font, measuredLine, 12, 122, theme.readoutColor, false);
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
