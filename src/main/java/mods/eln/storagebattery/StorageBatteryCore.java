package mods.eln.storagebattery;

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
 * Pure-Java 17 physical core for the Stationary Storage Battery.
 * <p>
 * Models an electrochemical cell bank as an open-circuit {@link VoltageSource} {@code U_ocv(charge)}
 * referenced to ground ({@code null}) in series with an internal {@link Resistor} ({@code R_s}),
 * a parallel self-discharge {@link Resistor} ({@code R_p}), and a port {@link ElectricalLoad}.
 * <p>
 * Joule losses {@code I^2 * R_s} are accumulated over electrical substeps and transferred into a slow
 * {@link ThermalLoad} once per tick, ensuring exact energy conservation regardless of
 * {@code electricalInterSystemOverSampling}.
 * Protected by {@link ThermalWatchdog} and {@link VoltageWatchdog} via {@link IDestructible}.
 */
public class StorageBatteryCore {
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double MIN_LIFE = 0.1;

    private final StorageBatteryTier tier;

    private final ElectricalLoad internalLoad = new ElectricalLoad();
    private final ElectricalLoad portLoad = new ElectricalLoad();
    private final VoltageSource voltageSource;
    private final Resistor internalResistor;
    private final Resistor selfDischargeResistor;
    private final Resistor portPullDown;

    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ThermalWatchdog thermalWatchdog;
    private final VoltageWatchdog voltageWatchdog;

    private final IProcess electricalProcess = this::stepElectrical;
    private final IProcess thermalSlowProcess = this::stepThermalLosses;
    private final IProcess slowProcess = this::stepSlow;

    private double life = 1.0;
    private double qNormalized;
    private boolean agingEnabled = true;
    private double accumulatedLossEnergyJ = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public StorageBatteryCore(StorageBatteryTier tier) {
        this(tier, null);
    }

    /**
     * Creates a battery core with an optional deterministic random-factor supplier
     * for {@link ThermalWatchdog} and {@link VoltageWatchdog} (useful in unit tests).
     */
    public StorageBatteryCore(StorageBatteryTier tier, DoubleSupplier watchdogRandomSupplier) {
        if (tier == null) {
            throw new IllegalArgumentException("tier must not be null");
        }
        this.tier = tier;
        this.qNormalized = clamp(tier.getDefaultCharge(), 0.0, 1.0);

        this.portLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);

        this.voltageSource = new VoltageSource("batSrc", internalLoad, null);
        this.internalResistor = new Resistor(internalLoad, portLoad)
                .setResistance(tier.getInternalResistanceOhm());
        this.selfDischargeResistor = new Resistor(internalLoad, null)
                .setResistance(tier.getSelfDischargeResistanceOhm());
        this.portPullDown = new Resistor(portLoad, null).pullDown();

        this.thermalLoad.set(
                tier.getThermalRsKPerW(),
                tier.getThermalRpKPerW(),
                tier.getThermalCapacityJPerK()
        );
        this.thermalLoad.setAsSlow();

        if (watchdogRandomSupplier != null) {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier);
            this.voltageWatchdog = new VoltageWatchdog(portLoad::getVoltage, watchdogRandomSupplier);
        } else {
            this.thermalWatchdog = new ThermalWatchdog(thermalLoad::getTemperature);
            this.voltageWatchdog = new VoltageWatchdog(portLoad::getVoltage);
        }
        this.thermalWatchdog.setTemperatureLimits(
                tier.getThermalWarmLimitRelC(),
                tier.getThermalCoolLimitRelC()
        );
        this.voltageWatchdog.setNominalVoltage(tier.getNominalVoltage());

        this.voltageSource.setVoltage(computeOpenCircuitVoltage());
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        attachedSimulator = simulator;

        voltageSource.setVoltage(computeOpenCircuitVoltage());

        simulator.addElectricalLoad(internalLoad);
        simulator.addElectricalLoad(portLoad);
        simulator.addElectricalComponent(voltageSource);
        simulator.addElectricalComponent(internalResistor);
        simulator.addElectricalComponent(selfDischargeResistor);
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
        simulator.removeElectricalComponent(selfDischargeResistor);
        simulator.removeElectricalComponent(internalResistor);
        simulator.removeElectricalComponent(voltageSource);
        simulator.removeElectricalLoad(portLoad);
        simulator.removeElectricalLoad(internalLoad);

        if (attachedSimulator == simulator) {
            attachedSimulator = null;
        }
    }

    private void stepElectrical(double dtSub) {
        if (destroyed || dtSub <= 0.0) {
            return;
        }
        double current = voltageSource.getCurrent();
        if (Double.isFinite(current)) {
            qNormalized = clamp(
                    qNormalized - (current * dtSub) / tier.getQNominalCoulomb(),
                    0.0,
                    life
            );
        }
        voltageSource.setVoltage(computeOpenCircuitVoltage());

        double lossPower = internalResistor.getPower();
        if (Double.isFinite(lossPower) && lossPower > 0.0) {
            accumulatedLossEnergyJ += lossPower * dtSub;
        }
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
        if (agingEnabled && life > MIN_LIFE) {
            double normI = Math.abs(getCurrent()) / tier.getNominalCurrent();
            double newLife = Math.max(
                    MIN_LIFE,
                    life - normI * normI * tier.getLifeNominalLostPerSecond() * dtTick
            );
            changeLife(newLife);
        }

        boolean tripped = thermalWatchdog.process(dtTick) | voltageWatchdog.process(dtTick);
        if (tripped) {
            destroyed = true;
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public void changeLife(double newLife) {
        double clampedLife = clamp(newLife, MIN_LIFE, 1.0);
        if (clampedLife < life) {
            qNormalized *= clampedLife / life;
        }
        life = clampedLife;
        qNormalized = clamp(qNormalized, 0.0, life);
        voltageSource.setVoltage(computeOpenCircuitVoltage());
    }

    public double computeOpenCircuitVoltage() {
        return Math.max(0.0, StorageBatteryTier.evaluateNormalizedVoltage(getCharge()) * tier.getNominalVoltage());
    }

    public StorageBatteryTier getTier() {
        return tier;
    }

    public ElectricalLoad getPortLoad() {
        return portLoad;
    }

    public ElectricalLoad getInternalLoad() {
        return internalLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    /**
     * @return normalized state of charge in {@code [0.0, 1.0]}.
     */
    public double getCharge() {
        if (life <= 0.0) {
            return 0.0;
        }
        return clamp(qNormalized / life, 0.0, 1.0);
    }

    public void setCharge(double charge) {
        this.qNormalized = clamp(charge, 0.0, 1.0) * life;
        this.voltageSource.setVoltage(computeOpenCircuitVoltage());
    }

    public double getLife() {
        return life;
    }

    public void setLife(double life) {
        this.life = clamp(life, MIN_LIFE, 1.0);
        this.qNormalized = clamp(this.qNormalized, 0.0, this.life);
        this.voltageSource.setVoltage(computeOpenCircuitVoltage());
    }

    public boolean isAgingEnabled() {
        return agingEnabled;
    }

    public void setAgingEnabled(boolean agingEnabled) {
        this.agingEnabled = agingEnabled;
    }

    /**
     * @return terminal voltage in Volts.
     */
    public double getTerminalVoltage() {
        return portLoad.getVoltage();
    }

    /**
     * @return battery current in Amperes (positive = discharging, negative = charging).
     */
    public double getCurrent() {
        double current = voltageSource.getCurrent();
        return Double.isFinite(current) ? current : 0.0;
    }

    /**
     * @return stored energy in Joules, accounting for current {@code charge} and {@code life}.
     */
    public double getStoredEnergyJ() {
        return StorageBatteryTier.evaluateNormalizedEnergy(getCharge())
                * tier.getQNominalCoulomb()
                * life
                * tier.getNominalVoltage();
    }

    /**
     * @return maximum storable energy in Joules at {@code charge = 1.0} for current {@code life}.
     */
    public double getMaxEnergyJ() {
        return tier.getEnergyCapacityJ() * life;
    }

    /**
     * @return absolute battery temperature in degrees Celsius ({@code T_rel + 20.0}).
     */
    public double getTemperatureCelsius() {
        return thermalLoad.getTemperature() + PhysicalConstant.ambientTemperatureCelsius;
    }

    /**
     * @return relative battery temperature in degrees Celsius above ambient.
     */
    public double getRelativeTemperatureCelsius() {
        return thermalLoad.getTemperature();
    }

    public void restoreState(double charge, double life, double relativeTempC) {
        this.life = clamp(life, MIN_LIFE, 1.0);
        this.qNormalized = clamp(charge, 0.0, 1.0) * this.life;
        if (Double.isFinite(relativeTempC)) {
            this.thermalLoad.temperatureCelsius = relativeTempC;
        }
        this.voltageSource.setVoltage(computeOpenCircuitVoltage());
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible;
    }

    public boolean isDestroyed() {
        return destroyed;
    }
}
