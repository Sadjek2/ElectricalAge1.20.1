package mods.eln.battery;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.misc.MnaConst;

/**
 * Pure-Java 17 simulation core for {@link BatteryChargerBlockEntity}, enabling deterministic unit testing
 * without Minecraft world dependencies.
 * <p>
 * Models a single electrical port ({@code R_s = 0.0125} &Omega;) connected to a resistive load
 * ({@code R_p = U_nom^2 / P_nom} when active, or {@link MnaConst#highImpedance} when toggled off
 * or all present batteries are full) and a {@link VoltageWatchdog} at {@code 1.3 * U_nom}.
 */
public class BatteryChargerCore {
    public static final int SLOT_COUNT = 4;
    public static final double DEFAULT_NOMINAL_VOLTAGE = 50.0;
    public static final double DEFAULT_NOMINAL_POWER = 800.0;
    public static final double PORT_SERIES_RESISTANCE = 0.0125;

    private final double nominalVoltage;
    private final double nominalPower;
    private final double nominalResistance;

    private ElectricalLoad electricalLoad;
    private Resistor powerResistor;
    private VoltageWatchdog watchdog;
    private IProcess slowProcess;
    private IProcess watchdogProcess;

    private boolean powerOn = true;
    private double storedVoltage = 0.0;

    private final boolean[] slotPresent = new boolean[SLOT_COUNT];
    private final double[] slotEnergy = new double[SLOT_COUNT];
    private final double[] slotMaxEnergy = new double[SLOT_COUNT];
    private final double[] slotChargePower = new double[SLOT_COUNT];
    private boolean dirty = false;

    public BatteryChargerCore() {
        this(DEFAULT_NOMINAL_VOLTAGE, DEFAULT_NOMINAL_POWER);
    }

    public BatteryChargerCore(double nominalVoltage, double nominalPower) {
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.nominalResistance = (nominalVoltage * nominalVoltage) / nominalPower;
    }

    public void attachToSimulator(Simulator sim, IDestructible destructible) {
        electricalLoad = new ElectricalLoad();
        electricalLoad.setSerialResistance(PORT_SERIES_RESISTANCE);
        electricalLoad.setVoltage(storedVoltage);

        powerResistor = new Resistor(electricalLoad, null);

        watchdog = new VoltageWatchdog(electricalLoad::getVoltage);
        watchdog.setNominalVoltage(nominalVoltage);
        watchdog.setDestroys(destructible);

        slowProcess = this::slowStep;
        watchdogProcess = watchdog::process;

        sim.addElectricalLoad(electricalLoad);
        sim.addElectricalComponent(powerResistor);
        sim.addSlowProcess(slowProcess);
        sim.addSlowProcess(watchdogProcess);

        updateResistor();
    }

    public void detachFromSimulator(Simulator sim) {
        if (electricalLoad != null) {
            storedVoltage = electricalLoad.getVoltage();
        }
        if (sim != null) {
            if (watchdogProcess != null) {
                sim.removeSlowProcess(watchdogProcess);
            }
            if (slowProcess != null) {
                sim.removeSlowProcess(slowProcess);
            }
            if (powerResistor != null) {
                sim.removeElectricalComponent(powerResistor);
            }
            if (electricalLoad != null) {
                sim.removeElectricalLoad(electricalLoad);
            }
        }
        watchdogProcess = null;
        slowProcess = null;
        watchdog = null;
        powerResistor = null;
        electricalLoad = null;
    }

    /**
     * Advances battery charging for {@code dt} seconds, distributing available resistor power
     * {@code P = U^2 / R_p} proportionally across non-full batteries.
     */
    public void slowStep(double dt) {
        if (dt <= 0.0) {
            return;
        }
        if (!powerOn || !hasNonFullBattery()) {
            setHighImpedance();
            return;
        }

        double u = electricalLoad != null ? electricalLoad.getVoltage() : 0.0;
        double r = powerResistor != null ? powerResistor.getResistance() : MnaConst.highImpedance;
        double availablePower = (r > 0.0 && r < MnaConst.highImpedance * 0.5) ? (u * u / r) : 0.0;

        double totalRequestedPower = 0.0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (slotPresent[i] && slotEnergy[i] < slotMaxEnergy[i]) {
                totalRequestedPower += Math.max(0.0, slotChargePower[i]);
            }
        }

        if (totalRequestedPower <= 0.0) {
            setHighImpedance();
            return;
        }

        if (availablePower > 0.0) {
            double scale = Math.min(1.0, availablePower / totalRequestedPower);
            for (int i = 0; i < SLOT_COUNT; i++) {
                if (!slotPresent[i]) {
                    continue;
                }
                double remaining = slotMaxEnergy[i] - slotEnergy[i];
                if (remaining <= 0.0) {
                    continue;
                }
                double maxAdd = Math.min(slotChargePower[i] * scale * dt, remaining);
                if (maxAdd > 0.0) {
                    slotEnergy[i] += maxAdd;
                    dirty = true;
                }
            }
        }

        updateResistor();
    }

    /**
     * Updates the MNA load resistor to {@code R_p} when active and charging, or high impedance otherwise.
     */
    public void updateResistor() {
        if (powerResistor == null) {
            return;
        }
        if (powerOn && hasNonFullBattery()) {
            powerResistor.setResistance(nominalResistance);
        } else {
            powerResistor.highImpedance();
        }
    }

    private void setHighImpedance() {
        if (powerResistor != null) {
            powerResistor.highImpedance();
        }
    }

    public boolean hasNonFullBattery() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (slotPresent[i] && slotEnergy[i] < slotMaxEnergy[i] - 1e-9) {
                return true;
            }
        }
        return false;
    }

    public void setSlot(int slot, boolean present, double energy, double maxEnergy, double chargePower) {
        if (slot < 0 || slot >= SLOT_COUNT) {
            return;
        }
        slotPresent[slot] = present;
        slotMaxEnergy[slot] = present ? Math.max(0.0, maxEnergy) : 0.0;
        slotEnergy[slot] = present ? Math.max(0.0, Math.min(energy, slotMaxEnergy[slot])) : 0.0;
        slotChargePower[slot] = present ? Math.max(0.0, chargePower) : 0.0;
        updateResistor();
    }

    public boolean isSlotPresent(int slot) {
        return slot >= 0 && slot < SLOT_COUNT && slotPresent[slot];
    }

    public double getSlotEnergy(int slot) {
        return (slot >= 0 && slot < SLOT_COUNT) ? slotEnergy[slot] : 0.0;
    }

    public double getSlotMaxEnergy(int slot) {
        return (slot >= 0 && slot < SLOT_COUNT) ? slotMaxEnergy[slot] : 0.0;
    }

    public boolean isSlotFull(int slot) {
        return isSlotPresent(slot) && slotEnergy[slot] >= slotMaxEnergy[slot] - 1e-9;
    }

    public boolean consumeDirty() {
        boolean wasDirty = dirty;
        dirty = false;
        return wasDirty;
    }

    public boolean isPowerOn() {
        return powerOn;
    }

    public void setPowerOn(boolean powerOn) {
        this.powerOn = powerOn;
        updateResistor();
    }

    public void togglePowerOn() {
        setPowerOn(!this.powerOn);
    }

    public double getNominalVoltage() {
        return nominalVoltage;
    }

    public double getNominalPower() {
        return nominalPower;
    }

    public double getNominalResistance() {
        return nominalResistance;
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public Resistor getPowerResistor() {
        return powerResistor;
    }

    public double getVoltage() {
        return electricalLoad != null ? electricalLoad.getVoltage() : storedVoltage;
    }

    public double getCurrent() {
        return electricalLoad != null ? electricalLoad.getCurrent() : 0.0;
    }

    public double getPower() {
        if (powerResistor == null || powerResistor.getResistance() >= MnaConst.highImpedance * 0.5) {
            return 0.0;
        }
        double u = getVoltage();
        return (u * u) / powerResistor.getResistance();
    }

    public double getStoredVoltage() {
        return electricalLoad != null ? electricalLoad.getVoltage() : storedVoltage;
    }

    public void setStoredVoltage(double storedVoltage) {
        this.storedVoltage = Double.isFinite(storedVoltage) ? storedVoltage : 0.0;
        if (electricalLoad != null) {
            electricalLoad.setVoltage(this.storedVoltage);
        }
    }
}
