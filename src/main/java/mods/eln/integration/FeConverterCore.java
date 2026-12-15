package mods.eln.integration;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;

import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 physical & energy-conversion core for the Forge Energy <-> ElectricalAge converter.
 * <p>
 * Topology:
 * <ul>
 *   <li>{@link #internalLoad} driven by {@link #voltageSource} referenced to ground ({@code null})</li>
 *   <li>{@link #seriesResistor} connecting {@link #internalLoad} to {@link #portLoad}</li>
 *   <li>{@link #portPullDown} providing a high-impedance ground reference on {@link #portLoad}</li>
 * </ul>
 * Conversion losses are accumulated over electrical substeps and injected into a slow
 * {@link ThermalLoad} once per tick, protected by {@link ThermalWatchdog} and {@link VoltageWatchdog}.
 */
public class FeConverterCore {
    public static final double NOMINAL_VOLTAGE_V = 200.0;
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double ELN_LOAD_RESISTANCE_OHM = 20.0; // 200^2 / 20 = 2000 W
    public static final double FE_TO_ELN_SOURCE_RESISTANCE_OHM = 0.5;
    public static final double DEFAULT_FE_PER_JOULE = 2.5;
    public static final double DEFAULT_EFFICIENCY = 0.90;
    public static final int DEFAULT_MAX_FE_STORAGE = 100_000;
    public static final int DEFAULT_MAX_FE_IO_PER_TICK = 2_000;
    public static final double THERMAL_WARM_LIMIT_REL_C = 80.0;
    public static final double THERMAL_COOL_LIMIT_REL_C = -100.0;

    private final double fePerJoule;
    private final double efficiency;
    private final int maxFeStorage;
    private final int maxFeIoPerTick;

    private final ElectricalLoad internalLoad = new ElectricalLoad();
    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final VoltageSource voltageSource;
    private final Resistor seriesResistor;
    private final Resistor portPullDown;

    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ThermalWatchdog thermalWatchdog;
    private final VoltageWatchdog voltageWatchdog;

    private final IProcess electricalProcess = this::stepElectrical;
    private final IProcess thermalSlowProcess = this::stepThermalLosses;
    private final IProcess slowProcess = this::stepSlow;

    private FeConverterMode mode = FeConverterMode.ELN_TO_FE;
    private double storedFe = 0.0;
    private double accumulatedLossEnergyJ = 0.0;
    private double lastPowerW = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public FeConverterCore() {
        this(DEFAULT_FE_PER_JOULE, DEFAULT_EFFICIENCY, DEFAULT_MAX_FE_STORAGE, DEFAULT_MAX_FE_IO_PER_TICK, null);
    }

    public FeConverterCore(
            double fePerJoule,
            double efficiency,
            int maxFeStorage,
            int maxFeIoPerTick,
            DoubleSupplier watchdogRandomSupplier
    ) {
        if (!Double.isFinite(fePerJoule) || fePerJoule <= 0.0) {
            throw new IllegalArgumentException("fePerJoule must be positive and finite");
        }
        if (!Double.isFinite(efficiency) || efficiency <= 0.0 || efficiency > 1.0) {
            throw new IllegalArgumentException("efficiency must be in (0, 1]");
        }
        if (maxFeStorage <= 0 || maxFeIoPerTick <= 0) {
            throw new IllegalArgumentException("maxFeStorage and maxFeIoPerTick must be positive");
        }

        this.fePerJoule = fePerJoule;
        this.efficiency = efficiency;
        this.maxFeStorage = maxFeStorage;
        this.maxFeIoPerTick = maxFeIoPerTick;

        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        this.voltageSource = new VoltageSource("feConvSrc", internalLoad, null);
        this.seriesResistor = new Resistor(internalLoad, portLoad);
        this.portPullDown = new Resistor(portLoad, null).pullDown();

        this.thermalLoad.set(0.02, 15.0, 1500.0);
        this.thermalLoad.setAsSlow();

        if (watchdogRandomSupplier != null) {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier);
            this.voltageWatchdog = new VoltageWatchdog(portLoad::getVoltage, watchdogRandomSupplier);
        } else {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature);
            this.voltageWatchdog = new VoltageWatchdog(portLoad::getVoltage);
        }
        this.thermalWatchdog.setTemperatureLimits(THERMAL_WARM_LIMIT_REL_C, THERMAL_COOL_LIMIT_REL_C);
        this.voltageWatchdog.setNominalVoltage(NOMINAL_VOLTAGE_V);

        updateCircuitParameters();
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;
        updateCircuitParameters();

        simulator.addElectricalLoad(internalLoad);
        simulator.addElectricalLoad(portLoad);
        simulator.addElectricalComponent(voltageSource);
        simulator.addElectricalComponent(seriesResistor);
        simulator.addElectricalComponent(portPullDown);
        simulator.addThermalLoad(thermalLoad);

        simulator.addElectricalProcess(electricalProcess);
        simulator.addThermalSlowProcess(thermalSlowProcess);
        simulator.addSlowProcess(slowProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        simulator.removeSlowProcess(slowProcess);
        simulator.removeThermalSlowProcess(thermalSlowProcess);
        simulator.removeElectricalProcess(electricalProcess);

        simulator.removeThermalLoad(thermalLoad);
        simulator.removeElectricalComponent(portPullDown);
        simulator.removeElectricalComponent(seriesResistor);
        simulator.removeElectricalComponent(voltageSource);
        simulator.removeElectricalLoad(portLoad);
        simulator.removeElectricalLoad(internalLoad);

        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void updateCircuitParameters() {
        if (destroyed) {
            voltageSource.setVoltage(0.0);
            seriesResistor.highImpedance();
            return;
        }
        if (mode == FeConverterMode.ELN_TO_FE) {
            voltageSource.setVoltage(0.0);
            if (storedFe < maxFeStorage) {
                seriesResistor.setResistance(ELN_LOAD_RESISTANCE_OHM);
            } else {
                seriesResistor.highImpedance();
            }
        } else {
            if (storedFe > 1e-6) {
                voltageSource.setVoltage(NOMINAL_VOLTAGE_V);
                seriesResistor.setResistance(FE_TO_ELN_SOURCE_RESISTANCE_OHM);
            } else {
                voltageSource.setVoltage(0.0);
                seriesResistor.highImpedance();
            }
        }
    }

    private void stepElectrical(double dtSub) {
        if (destroyed || dtSub <= 0.0) {
            lastPowerW = 0.0;
            updateCircuitParameters();
            return;
        }

        double vPort = portLoad.getVoltage();
        if (!Double.isFinite(vPort)) {
            vPort = 0.0;
        }

        if (mode == FeConverterMode.ELN_TO_FE) {
            double r = seriesResistor.getResistance();
            if (r < 1e9 && storedFe < maxFeStorage) {
                double pAbsorbed = (vPort * vPort) / r;
                if (Double.isFinite(pAbsorbed) && pAbsorbed > 0.0) {
                    double dE = pAbsorbed * dtSub;
                    double dFe = dE * efficiency * fePerJoule;
                    double roomFe = maxFeStorage - storedFe;
                    double acceptedFe = Math.min(roomFe, dFe);
                    storedFe += acceptedFe;
                    double usedFraction = dFe > 0.0 ? (acceptedFe / dFe) : 0.0;
                    accumulatedLossEnergyJ += dE * usedFraction * (1.0 - efficiency);
                    lastPowerW = pAbsorbed;
                } else {
                    lastPowerW = 0.0;
                }
            } else {
                lastPowerW = 0.0;
            }
        } else {
            double r = seriesResistor.getResistance();
            double vSrc = voltageSource.getVoltage();
            if (r < 1e9 && vSrc > 0.0 && storedFe > 1e-6) {
                double current = (vSrc - vPort) / r;
                double pDelivered = Math.max(0.0, vPort * current);
                double pResistorLoss = current * current * r;
                if (Double.isFinite(pDelivered) && (pDelivered > 0.0 || pResistorLoss > 0.0)) {
                    double totalElectricalOutJ = (pDelivered + pResistorLoss) * dtSub;
                    double requiredFe = (totalElectricalOutJ / efficiency) * fePerJoule;
                    double consumedFe = Math.min(storedFe, requiredFe);
                    storedFe -= consumedFe;
                    double ratio = requiredFe > 0.0 ? (consumedFe / requiredFe) : 0.0;
                    double conversionLossJ = (totalElectricalOutJ / efficiency) * (1.0 - efficiency) * ratio;
                    accumulatedLossEnergyJ += (pResistorLoss * dtSub * ratio) + conversionLossJ;
                    lastPowerW = pDelivered * ratio;
                } else {
                    lastPowerW = 0.0;
                }
            } else {
                lastPowerW = 0.0;
            }
        }

        updateCircuitParameters();
    }

    private void stepThermalLosses(double dtTick) {
        if (dtTick > 0.0 && accumulatedLossEnergyJ > 0.0) {
            thermalLoad.movePowerTo(accumulatedLossEnergyJ / dtTick);
            accumulatedLossEnergyJ = 0.0;
        }
    }

    private void stepSlow(double dtTick) {
        if (destroyed || dtTick <= 0.0) {
            return;
        }
        boolean tripped = thermalWatchdog.process(dtTick) | voltageWatchdog.process(dtTick);
        if (tripped) {
            destroyed = true;
            lastPowerW = 0.0;
            updateCircuitParameters();
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    // --- Forge Energy compatible storage operations ---

    public int receiveEnergy(int maxReceive, boolean simulate) {
        if (!canReceiveFe() || maxReceive <= 0) {
            return 0;
        }
        int room = Math.max(0, maxFeStorage - getEnergyStored());
        int accepted = Math.min(room, Math.min(maxFeIoPerTick, maxReceive));
        if (!simulate && accepted > 0) {
            storedFe = Math.min(maxFeStorage, storedFe + accepted);
            updateCircuitParameters();
        }
        return accepted;
    }

    public int extractEnergy(int maxExtract, boolean simulate) {
        if (!canExtractFe() || maxExtract <= 0) {
            return 0;
        }
        int available = getEnergyStored();
        int extracted = Math.min(available, Math.min(maxFeIoPerTick, maxExtract));
        if (!simulate && extracted > 0) {
            storedFe = Math.max(0.0, storedFe - extracted);
            updateCircuitParameters();
        }
        return extracted;
    }

    public boolean canReceiveFe() {
        return !destroyed && mode == FeConverterMode.FE_TO_ELN;
    }

    public boolean canExtractFe() {
        return !destroyed && mode == FeConverterMode.ELN_TO_FE;
    }

    public int getEnergyStored() {
        return (int) Math.floor(Math.max(0.0, Math.min(maxFeStorage, storedFe)));
    }

    public double getStoredFeExact() {
        return storedFe;
    }

    public void setStoredFe(double storedFe) {
        if (!Double.isFinite(storedFe)) {
            this.storedFe = 0.0;
        } else {
            this.storedFe = Math.max(0.0, Math.min(maxFeStorage, storedFe));
        }
        updateCircuitParameters();
    }

    public int getMaxEnergyStored() {
        return maxFeStorage;
    }

    public int getMaxFeIoPerTick() {
        return maxFeIoPerTick;
    }

    // --- Getters & configuration ---

    public FeConverterMode getMode() {
        return mode;
    }

    public void setMode(FeConverterMode mode) {
        if (mode != null && this.mode != mode) {
            this.mode = mode;
            updateCircuitParameters();
        }
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public double getPortVoltageV() {
        double v = portLoad.getVoltage();
        return Double.isFinite(v) ? v : 0.0;
    }

    public double getPortCurrentA() {
        double i = portLoad.getCurrent();
        return Double.isFinite(i) ? i : 0.0;
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public double getTemperatureCelsius() {
        return PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
    }

    public void setRelativeTemperatureC(double relativeTempC) {
        if (Double.isFinite(relativeTempC)) {
            thermalLoad.temperatureCelsius = relativeTempC;
        }
    }

    public double getRelativeTemperatureC() {
        return thermalLoad.getTemperature();
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }
}
