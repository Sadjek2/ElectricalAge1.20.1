package mods.eln.breaker;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import net.minecraft.nbt.CompoundTag;

/**
 * Pure-Java 17 simulation core for {@link ElectricalBreakerBlockEntity}, enabling deterministic unit testing
 * without Minecraft world dependencies.
 * <p>
 * Mirrors 1.7.10 {@code ElectricalBreakerElement} + {@code ElectricalBreakerCutProcess}:
 * <ul>
 *     <li>Two electrical ports ({@code aLoad}, {@code bLoad}) with LV series resistance
 *     {@value #R_S} &Omega;.</li>
 *     <li>Internal {@link Resistor} switch ({@value #R_CLOSED} &Omega; when closed, high impedance when open)
 *     plus ground pull-downs on both ports.</li>
 *     <li>Thermal trip accumulator {@code T} integrating {@code P = I^2 * R_s * 2.0 - T / R_p * 0.9}
 *     over {@code C}, tripping open when {@code T > 0.8 * T_warmLimit}, {@code U >= voltageMax},
 *     or {@code U < voltageMin}.</li>
 * </ul>
 */
public class ElectricalBreakerCore {
    public static final double R_S = 0.0125;
    public static final double R_CLOSED = R_S * 2.0;
    public static final double C_THERMAL = 3.323;
    public static final double R_P = 1.0 / 0.111;
    public static final double T_WARM_LIMIT = 130.0;
    public static final double THERMAL_TRIP_THRESHOLD = 0.8 * T_WARM_LIMIT;

    public static final double DEFAULT_VOLTAGE_MIN = 0.0;
    public static final double DEFAULT_VOLTAGE_MAX = 65.0;
    public static final double NOMINAL_VOLTAGE = 50.0;
    public static final double NOMINAL_CURRENT = 25.0;

    private static final String TAG_SWITCH_STATE = "ElnSwitchState";
    private static final String TAG_VOLTAGE_MIN = "ElnVoltageMin";
    private static final String TAG_VOLTAGE_MAX = "ElnVoltageMax";
    private static final String TAG_THERMAL_T = "ElnThermalT";
    private static final String TAG_A_VOLTAGE = "ElnAVoltage";
    private static final String TAG_B_VOLTAGE = "ElnBVoltage";

    private ElectricalLoad aLoad;
    private ElectricalLoad bLoad;
    private Resistor switchResistor;
    private Resistor pullDownA;
    private Resistor pullDownB;
    private IProcess cutProcess;

    private boolean switchState = false;
    private double voltageMin = DEFAULT_VOLTAGE_MIN;
    private double voltageMax = DEFAULT_VOLTAGE_MAX;
    private double thermalAccumulator = 0.0;

    private double aVoltage = 0.0;
    private double bVoltage = 0.0;
    private double current = 0.0;

    private Runnable onSwitchStateChanged;

    public void setOnSwitchStateChanged(Runnable onSwitchStateChanged) {
        this.onSwitchStateChanged = onSwitchStateChanged;
    }

    /**
     * Registers loads, switch resistor, pull-downs, and thermal/voltage cut process into {@code sim}.
     */
    public void attachToSimulator(Simulator sim) {
        aLoad = new ElectricalLoad();
        aLoad.setSerialResistance(R_S);
        aLoad.setVoltage(aVoltage);

        bLoad = new ElectricalLoad();
        bLoad.setSerialResistance(R_S);
        bLoad.setVoltage(bVoltage);

        switchResistor = new Resistor(aLoad, bLoad);
        refreshSwitchResistor();

        pullDownA = new Resistor(aLoad, null).pullDown();
        pullDownB = new Resistor(bLoad, null).pullDown();
        cutProcess = this::electricalStep;

        sim.addElectricalLoad(aLoad);
        sim.addElectricalLoad(bLoad);
        sim.addElectricalComponent(switchResistor);
        sim.addElectricalComponent(pullDownA);
        sim.addElectricalComponent(pullDownB);
        sim.addElectricalProcess(cutProcess);
    }

    /**
     * Unregisters all owned loads, components, and processes from {@code sim}.
     */
    public void detachFromSimulator(Simulator sim) {
        if (cutProcess != null) {
            sim.removeElectricalProcess(cutProcess);
        }
        if (switchResistor != null) {
            sim.removeElectricalComponent(switchResistor);
        }
        if (pullDownA != null) {
            sim.removeElectricalComponent(pullDownA);
        }
        if (pullDownB != null) {
            sim.removeElectricalComponent(pullDownB);
        }
        if (aLoad != null) {
            sim.removeElectricalLoad(aLoad);
        }
        if (bLoad != null) {
            sim.removeElectricalLoad(bLoad);
        }
        cutProcess = null;
        switchResistor = null;
        pullDownA = null;
        pullDownB = null;
        aLoad = null;
        bLoad = null;
    }

    /**
     * Steps the thermal trip accumulator and checks overcurrent/overvoltage/undervoltage trip conditions.
     */
    public void electricalStep(double dt) {
        if (dt <= 0.0 || !Double.isFinite(dt)) {
            return;
        }
        double u = aLoad != null ? aLoad.getVoltage() : aVoltage;
        double i = aLoad != null ? aLoad.getCurrent() : current;

        double power = i * i * R_S * 2.0 - thermalAccumulator / R_P * 0.9;
        thermalAccumulator = Math.max(0.0, thermalAccumulator + (power / C_THERMAL) * dt);

        if (thermalAccumulator > THERMAL_TRIP_THRESHOLD || u >= voltageMax || u < voltageMin) {
            setSwitchState(false);
        }
    }

    /**
     * Caches port voltages and current after {@link Simulator#step()}.
     */
    public void postSimulatorStep(double dtSeconds) {
        if (aLoad != null) {
            aVoltage = aLoad.getVoltage();
            current = aLoad.getCurrent();
        }
        if (bLoad != null) {
            bVoltage = bLoad.getVoltage();
        }
    }

    public void setSwitchState(boolean state) {
        if (this.switchState == state) {
            return;
        }
        this.switchState = state;
        refreshSwitchResistor();
        if (onSwitchStateChanged != null) {
            onSwitchStateChanged.run();
        }
    }

    public void toggleSwitch() {
        setSwitchState(!switchState);
    }

    public void refreshSwitchResistor() {
        if (switchResistor == null) {
            return;
        }
        if (!switchState) {
            switchResistor.highImpedance();
        } else {
            switchResistor.setResistance(R_CLOSED);
        }
    }

    public boolean isSwitchState() {
        return switchState;
    }

    public double getVoltageMin() {
        return voltageMin;
    }

    public void setVoltageMin(double voltageMin) {
        if (Double.isFinite(voltageMin)) {
            this.voltageMin = Math.max(0.0, voltageMin);
        }
    }

    public double getVoltageMax() {
        return voltageMax;
    }

    public void setVoltageMax(double voltageMax) {
        if (Double.isFinite(voltageMax)) {
            this.voltageMax = Math.max(0.0, voltageMax);
        }
    }

    public double getThermalAccumulator() {
        return thermalAccumulator;
    }

    public void setThermalAccumulator(double thermalAccumulator) {
        if (Double.isFinite(thermalAccumulator)) {
            this.thermalAccumulator = Math.max(0.0, thermalAccumulator);
        }
    }

    public double getThermalTripThreshold() {
        return THERMAL_TRIP_THRESHOLD;
    }

    public ElectricalLoad getALoad() {
        return aLoad;
    }

    public ElectricalLoad getBLoad() {
        return bLoad;
    }

    public Resistor getSwitchResistor() {
        return switchResistor;
    }

    public double getAVoltage() {
        return aVoltage;
    }

    public void setAVoltage(double aVoltage) {
        this.aVoltage = aVoltage;
        if (aLoad != null) {
            aLoad.setVoltage(aVoltage);
        }
    }

    public double getBVoltage() {
        return bVoltage;
    }

    public void setBVoltage(double bVoltage) {
        this.bVoltage = bVoltage;
        if (bLoad != null) {
            bLoad.setVoltage(bVoltage);
        }
    }

    public double getCurrent() {
        return current;
    }

    /**
     * Saves breaker state, voltage thresholds, thermal accumulator, and port voltages to NBT.
     */
    public void saveNbt(CompoundTag tag) {
        tag.putBoolean(TAG_SWITCH_STATE, switchState);
        tag.putDouble(TAG_VOLTAGE_MIN, voltageMin);
        tag.putDouble(TAG_VOLTAGE_MAX, voltageMax);
        tag.putDouble(TAG_THERMAL_T, thermalAccumulator);
        tag.putDouble(TAG_A_VOLTAGE, aVoltage);
        tag.putDouble(TAG_B_VOLTAGE, bVoltage);
    }

    /**
     * Loads breaker state, voltage thresholds, thermal accumulator, and port voltages from NBT.
     */
    public void loadNbt(CompoundTag tag) {
        this.switchState = tag.getBoolean(TAG_SWITCH_STATE);
        if (tag.contains(TAG_VOLTAGE_MIN)) {
            setVoltageMin(tag.getDouble(TAG_VOLTAGE_MIN));
        }
        if (tag.contains(TAG_VOLTAGE_MAX)) {
            setVoltageMax(tag.getDouble(TAG_VOLTAGE_MAX));
        }
        if (tag.contains(TAG_THERMAL_T)) {
            setThermalAccumulator(tag.getDouble(TAG_THERMAL_T));
        }
        if (tag.contains(TAG_A_VOLTAGE)) {
            setAVoltage(tag.getDouble(TAG_A_VOLTAGE));
        }
        if (tag.contains(TAG_B_VOLTAGE)) {
            setBVoltage(tag.getDouble(TAG_B_VOLTAGE));
        }
        refreshSwitchResistor();
    }
}
