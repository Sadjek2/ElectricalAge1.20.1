package mods.eln.capacitor;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.BipoleVoltageWatchdog;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Capacitor;
import mods.eln.sim.mna.component.Resistor;

/**
 * Pure-Java 17 simulation core for {@link PowerCapacitorBlockEntity}, enabling deterministic unit testing
 * without Minecraft world dependencies.
 * <p>
 * Mirrors 1.7.10 {@code PowerCapacitorElement} / {@code PowerCapacitorSixElement}:
 * <ul>
 *     <li>Two electrical ports ({@code positiveLoad} and {@code negativeLoad}) with series resistance
 *     {@value #PORT_SERIES_RESISTANCE} &Omega;.</li>
 *     <li>MNA {@link Capacitor} + self-discharge {@link Resistor} + ground pull-downs so floating ports remain solvable.</li>
 *     <li>{@code PunkProcess} anti-exploit: increasing capacitance while charged dissipates the artificial
 *     &Delta;E through a temporary low-resistance path until the excess energy is bled off.</li>
 *     <li>{@link BipoleVoltageWatchdog} triggers {@link IDestructible} on sustained overvoltage (&gt; 1.3 &times; U_nom).</li>
 * </ul>
 */
public class PowerCapacitorCore {
    public static final double BASE_VOLTAGE = 50.0;
    public static final double EMPTY_CAPACITANCE = 1e-6;
    public static final double EMPTY_NOMINAL_VOLTAGE = 10000.0;
    public static final double DEFAULT_DISCHARGE_TAU = 120_000.0;
    public static final double PORT_SERIES_RESISTANCE = 0.0125;
    private static final double[] E6_VALUES = {1.0, 1.5, 2.2, 3.3, 4.7, 6.8};
    private static final double E6_START_EXP = -1.0;

    private final double dischargeTau;

    private ElectricalLoad positiveLoad;
    private ElectricalLoad negativeLoad;
    private Capacitor capacitor;
    private Resistor dischargeResistor;
    private Resistor pullDownPositive;
    private Resistor pullDownNegative;
    private PunkProcess punkProcess;
    private BipoleVoltageWatchdog watchdog;
    private IProcess watchdogProcess;

    private int redstoneCount = 0;
    private int dielectricCount = 0;
    private double capacitance = EMPTY_CAPACITANCE;
    private double nominalVoltage = EMPTY_NOMINAL_VOLTAGE;
    private double stdDischargeResistance = DEFAULT_DISCHARGE_TAU / EMPTY_CAPACITANCE;

    private double positiveVoltage = 0.0;
    private double negativeVoltage = 0.0;
    private double prevCapVoltage = 0.0;
    private double current = 0.0;
    private double punkELeft = 0.0;
    private boolean fromNbt = false;

    public PowerCapacitorCore() {
        this(DEFAULT_DISCHARGE_TAU);
    }

    public PowerCapacitorCore(double dischargeTau) {
        this.dischargeTau = dischargeTau;
        this.stdDischargeResistance = dischargeTau / EMPTY_CAPACITANCE;
    }

    /**
     * Computes nominal voltage from the number of installed dielectric items.
     */
    public static double computeNominalVoltage(int dielectricCount) {
        if (dielectricCount <= 0) {
            return EMPTY_NOMINAL_VOLTAGE;
        }
        return DielectricItem.NOMINAL_VOLTAGE_PER_ITEM * dielectricCount;
    }

    /**
     * Computes capacitance (F) from redstone and dielectric item counts using the E6 series
     * scaled by {@code (U_nom / 50 V)^-2} so maximum stored energy per redstone remains constant.
     */
    public static double computeCapacitance(int redstoneCount, int dielectricCount) {
        if (redstoneCount <= 0 || dielectricCount <= 0) {
            return EMPTY_CAPACITANCE;
        }
        int x = redstoneCount - 1;
        int rot = x / E6_VALUES.length;
        int idx = x % E6_VALUES.length;
        double e6 = Math.pow(10.0, E6_START_EXP + rot) * E6_VALUES[idx];
        double uTemp = computeNominalVoltage(dielectricCount) / BASE_VOLTAGE;
        return e6 / (uTemp * uTemp);
    }

    public void attachToSimulator(Simulator sim, IDestructible destructible) {
        positiveLoad = new ElectricalLoad();
        positiveLoad.setSerialResistance(PORT_SERIES_RESISTANCE);
        positiveLoad.setVoltage(positiveVoltage);

        negativeLoad = new ElectricalLoad();
        negativeLoad.setSerialResistance(PORT_SERIES_RESISTANCE);
        negativeLoad.setVoltage(negativeVoltage);

        capacitor = new Capacitor(positiveLoad, negativeLoad);
        dischargeResistor = new Resistor(positiveLoad, negativeLoad);
        pullDownPositive = new Resistor(positiveLoad, null).pullDown();
        pullDownNegative = new Resistor(negativeLoad, null).pullDown();

        punkProcess = new PunkProcess();
        punkProcess.eLeft = punkELeft;

        watchdog = new BipoleVoltageWatchdog(capacitor);
        watchdog.setDestroys(destructible);
        watchdogProcess = watchdog::process;

        sim.addElectricalLoad(positiveLoad);
        sim.addElectricalLoad(negativeLoad);
        sim.addElectricalComponent(capacitor);
        sim.addElectricalComponent(dischargeResistor);
        sim.addElectricalComponent(pullDownPositive);
        sim.addElectricalComponent(pullDownNegative);
        sim.addElectricalProcess(punkProcess);
        sim.addSlowProcess(watchdogProcess);

        prevCapVoltage = positiveVoltage - negativeVoltage;
        applyPhysicalConfiguration();
    }

    public void detachFromSimulator(Simulator sim) {
        if (positiveLoad != null) {
            positiveVoltage = positiveLoad.getVoltage();
        }
        if (negativeLoad != null) {
            negativeVoltage = negativeLoad.getVoltage();
        }
        if (punkProcess != null) {
            punkELeft = punkProcess.eLeft;
        }

        if (sim != null) {
            if (watchdogProcess != null) {
                sim.removeSlowProcess(watchdogProcess);
            }
            if (punkProcess != null) {
                sim.removeElectricalProcess(punkProcess);
            }
            if (pullDownNegative != null) {
                sim.removeElectricalComponent(pullDownNegative);
            }
            if (pullDownPositive != null) {
                sim.removeElectricalComponent(pullDownPositive);
            }
            if (dischargeResistor != null) {
                sim.removeElectricalComponent(dischargeResistor);
            }
            if (capacitor != null) {
                sim.removeElectricalComponent(capacitor);
            }
            if (negativeLoad != null) {
                sim.removeElectricalLoad(negativeLoad);
            }
            if (positiveLoad != null) {
                sim.removeElectricalLoad(positiveLoad);
            }
        }

        positiveLoad = null;
        negativeLoad = null;
        capacitor = null;
        dischargeResistor = null;
        pullDownPositive = null;
        pullDownNegative = null;
        punkProcess = null;
        watchdog = null;
        watchdogProcess = null;
    }

    public void updateConfiguration(int redstoneCount, int dielectricCount) {
        this.redstoneCount = Math.max(0, redstoneCount);
        this.dielectricCount = Math.max(0, dielectricCount);
        applyPhysicalConfiguration();
    }

    private void applyPhysicalConfiguration() {
        double newNominal = computeNominalVoltage(dielectricCount);
        double newCap = computeCapacitance(redstoneCount, dielectricCount);

        double eOld = capacitor != null ? capacitor.getEnergy() : 0.0;
        this.nominalVoltage = newNominal;
        this.capacitance = newCap;
        this.stdDischargeResistance = dischargeTau / Math.max(EMPTY_CAPACITANCE, newCap);

        if (capacitor != null) {
            capacitor.setCoulombs(newCap);
        }
        if (watchdog != null) {
            watchdog.setNominalVoltage(newNominal);
            watchdog.reset();
        }
        if (punkProcess != null && dischargeResistor != null) {
            punkProcess.eLegaliseResistor = (newNominal * newNominal) / 400.0;
            if (fromNbt) {
                dischargeResistor.setResistance(stdDischargeResistance);
                fromNbt = false;
            } else {
                double deltaE = capacitor.getEnergy() - eOld;
                if (deltaE > 0.0) {
                    punkProcess.eLeft += deltaE;
                    dischargeResistor.setResistance(punkProcess.eLegaliseResistor);
                } else {
                    dischargeResistor.setResistance(stdDischargeResistance);
                }
            }
            punkELeft = punkProcess.eLeft;
        }
    }

    public void preSimulatorStep(double dtSeconds) {
        if (capacitor != null) {
            prevCapVoltage = capacitor.getVoltage();
        }
    }

    public void postSimulatorStep(double dtSeconds) {
        if (positiveLoad != null) {
            positiveVoltage = positiveLoad.getVoltage();
        }
        if (negativeLoad != null) {
            negativeVoltage = negativeLoad.getVoltage();
        }
        if (punkProcess != null) {
            punkELeft = punkProcess.eLeft;
        }
        if (capacitor != null && dtSeconds > 0.0) {
            double vNow = capacitor.getVoltage();
            double capCurrent = capacitance * (vNow - prevCapVoltage) / dtSeconds;
            double leakCurrent = dischargeResistor != null ? dischargeResistor.getCurrent() : 0.0;
            current = capCurrent + leakCurrent;
        } else {
            current = 0.0;
        }
    }

    public void setStoredState(double positiveVoltage, double negativeVoltage, double punkELeft) {
        this.positiveVoltage = Double.isFinite(positiveVoltage) ? positiveVoltage : 0.0;
        this.negativeVoltage = Double.isFinite(negativeVoltage) ? negativeVoltage : 0.0;
        this.punkELeft = (Double.isFinite(punkELeft) && punkELeft > 0.0) ? punkELeft : 0.0;
        this.fromNbt = true;

        if (positiveLoad != null) {
            positiveLoad.setVoltage(this.positiveVoltage);
        }
        if (negativeLoad != null) {
            negativeLoad.setVoltage(this.negativeVoltage);
        }
        if (punkProcess != null) {
            punkProcess.eLeft = this.punkELeft;
        }
        this.prevCapVoltage = this.positiveVoltage - this.negativeVoltage;
    }

    public ElectricalLoad getPositiveLoad() {
        return positiveLoad;
    }

    public ElectricalLoad getNegativeLoad() {
        return negativeLoad;
    }

    public Capacitor getCapacitor() {
        return capacitor;
    }

    public Resistor getDischargeResistor() {
        return dischargeResistor;
    }

    public int getRedstoneCount() {
        return redstoneCount;
    }

    public int getDielectricCount() {
        return dielectricCount;
    }

    public double getCapacitance() {
        return capacitance;
    }

    public double getNominalVoltage() {
        return nominalVoltage;
    }

    public double getPositiveVoltage() {
        return positiveLoad != null ? positiveLoad.getVoltage() : positiveVoltage;
    }

    public double getNegativeVoltage() {
        return negativeLoad != null ? negativeLoad.getVoltage() : negativeVoltage;
    }

    public double getVoltage() {
        return capacitor != null ? capacitor.getVoltage() : (positiveVoltage - negativeVoltage);
    }

    public double getCurrent() {
        return current;
    }

    public double getPower() {
        return getVoltage() * current;
    }

    public double getEnergy() {
        double v = getVoltage();
        return 0.5 * capacitance * v * v;
    }

    public double getMaxEnergy() {
        return 0.5 * capacitance * nominalVoltage * nominalVoltage;
    }

    public double getVoltagePercent() {
        if (nominalVoltage <= 0.0) {
            return 0.0;
        }
        return Math.min(100.0, Math.abs(getVoltage()) / nominalVoltage * 100.0);
    }

    public double getEnergyPercent() {
        double maxE = getMaxEnergy();
        if (maxE <= 0.0) {
            return 0.0;
        }
        return Math.min(100.0, getEnergy() / maxE * 100.0);
    }

    public double getPunkELeft() {
        return punkProcess != null ? punkProcess.eLeft : punkELeft;
    }

    private class PunkProcess implements IProcess {
        double eLeft = 0.0;
        double eLegaliseResistor = 100.0;

        @Override
        public void process(double time) {
            if (eLeft <= 0.0) {
                eLeft = 0.0;
                dischargeResistor.setResistance(stdDischargeResistance);
            } else {
                eLeft -= dischargeResistor.getPower() * time;
                if (eLeft <= 0.0) {
                    eLeft = 0.0;
                    dischargeResistor.setResistance(stdDischargeResistance);
                } else {
                    dischargeResistor.setResistance(eLegaliseResistor);
                }
            }
        }
    }
}
