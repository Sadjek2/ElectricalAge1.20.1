package mods.eln.thermal;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.IRootSystemPreStepProcess;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 physical core for Heat Turbines ({@code 50V} and {@code 200V}),
 * ported from {@code TurbineElement/TurbineElectricalProcess/TurbineThermalProcess} in 1.7.10.
 * <p>
 * Converts a temperature gradient ({@code ΔT = T_warm - T_cool}) into electrical power via:
 * <ul>
 *     <li>Thevenin-droop regulated {@link VoltageSource} with {@code 1.5 * P_nom} power cap;</li>
 *     <li>Carnot efficiency {@code η = max(0.05, |1 - T_cool_K / T_warm_K|)} drawing
 *         {@code P_in = PoutToPin(P_out) / η} from {@code warmLoad} to {@code coolLoad};</li>
 *     <li>Over-temperature ({@code 2 * nominalDeltaT}) and over-voltage ({@code nominalU}) watchdogs.</li>
 * </ul>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class HeatTurbineCore {
    public static final double MIN_CARNOT_EFFICIENCY = 0.05;
    public static final double MAX_POWER_OVERLOAD_FACTOR = 1.5;

    private final HeatTurbineTier tier;
    private final ElectricalLoad inputLoad = new ElectricalLoad();
    private final ElectricalLoad positiveLoad = new ElectricalLoad();
    private final Resistor internalResistor;
    private final VoltageSource voltageSource;

    private final ThermalLoad warmLoad = new ThermalLoad();
    private final ThermalLoad coolLoad = new ThermalLoad();

    private final ThermalWatchdog thermalWatchdog;
    private final VoltageWatchdog voltageWatchdog;

    private final IRootSystemPreStepProcess electricalPreStep;
    private final IProcess thermalStepProcess;
    private final IProcess slowWatchdogProcess;

    private double lastEfficiency = MIN_CARNOT_EFFICIENCY;
    private double lastElectricalPowerW = 0.0;
    private double lastThermalTransferW = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public HeatTurbineCore(HeatTurbineTier tier) {
        this(tier, null);
    }

    public HeatTurbineCore(HeatTurbineTier tier, @Nullable DoubleSupplier watchdogRandomSupplier) {
        this.tier = Objects.requireNonNull(tier, "tier");

        this.inputLoad.setSerialResistance(tier.electricalRsOhm());
        this.positiveLoad.setSerialResistance(tier.electricalRsOhm());
        this.internalResistor = new Resistor(inputLoad, positiveLoad).setResistance(tier.internalResistorOhm());
        this.voltageSource = new VoltageSource("HeatTurbineSource", positiveLoad, null);

        this.warmLoad.set(tier.thermalRsKPerW(), tier.thermalRpKPerW(), tier.thermalCapacityJPerK());
        this.warmLoad.setAsSlow();
        this.coolLoad.set(tier.thermalRsKPerW(), tier.thermalRpKPerW(), tier.thermalCapacityJPerK());
        this.coolLoad.setAsSlow();

        this.thermalWatchdog = watchdogRandomSupplier != null
                ? new ThermalWatchdog(warmLoad::getTemperature, watchdogRandomSupplier)
                : new ThermalWatchdog(warmLoad::getTemperature);
        this.thermalWatchdog.setMaximumTemperature(tier.warmLimitRelC());

        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(positiveLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(positiveLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(tier.nominalVoltageV());

        this.electricalPreStep = this::stepElectricalPre;
        this.thermalStepProcess = this::stepThermal;
        this.slowWatchdogProcess = this::stepWatchdogs;
    }

    public static double computeCarnotEfficiency(double warmRelC, double coolRelC) {
        double ambientK = PhysicalConstant.zeroCelsiusInKelvin + PhysicalConstant.ambientTemperatureCelsius;
        double warmK = warmRelC + ambientK;
        double coolK = coolRelC + ambientK;
        if (!Double.isFinite(warmK) || !Double.isFinite(coolK) || warmK <= 1e-6 || coolK <= 1e-6) {
            return MIN_CARNOT_EFFICIENCY;
        }
        double computed = Math.abs(1.0 - coolK / warmK);
        return Math.max(MIN_CARNOT_EFFICIENCY, computed);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.checkThermalLoad(tier.thermalRsKPerW(), tier.thermalRpKPerW(), tier.thermalCapacityJPerK());
        simulator.addElectricalLoad(inputLoad);
        simulator.addElectricalLoad(positiveLoad);
        simulator.addElectricalComponent(internalResistor);
        simulator.addElectricalComponent(voltageSource);
        if (simulator.mna != null) {
            simulator.mna.addProcess(electricalPreStep);
        }
        simulator.addThermalLoad(warmLoad);
        simulator.addThermalLoad(coolLoad);
        simulator.addThermalSlowProcess(thermalStepProcess);
        simulator.addSlowProcess(slowWatchdogProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowProcess(slowWatchdogProcess);
        target.removeThermalSlowProcess(thermalStepProcess);
        target.removeThermalLoad(warmLoad);
        target.removeThermalLoad(coolLoad);
        if (target.mna != null) {
            target.mna.removeProcess(electricalPreStep);
        }
        target.removeElectricalComponent(voltageSource);
        target.removeElectricalComponent(internalResistor);
        target.removeElectricalLoad(positiveLoad);
        target.removeElectricalLoad(inputLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    private void stepElectricalPre() {
        double deltaT = warmLoad.getTemperature() - coolLoad.getTemperature();
        double targetU = tier.lookupTargetVoltage(deltaT);

        SubSystem subSystem = positiveLoad.getSubSystem();
        if (subSystem == null) {
            voltageSource.setVoltage(0.0);
            return;
        }

        SubSystem.Thevenin th = subSystem.getTh(positiveLoad, voltageSource);
        double ut;
        if (targetU < th.voltage) {
            ut = th.voltage;
        } else if (targetU <= 0.0) {
            ut = 0.0;
        } else if (th.isHighImpedance() || th.resistance <= 1e-12) {
            ut = targetU;
        } else {
            double a = 1.0 / th.resistance;
            double b = tier.powerOutPerDeltaU() - th.voltage / th.resistance;
            double c = -tier.powerOutPerDeltaU() * targetU;
            double disc = Math.max(0.0, b * b - 4.0 * a * c);
            ut = (-b + Math.sqrt(disc)) / (2.0 * a);
        }

        if (!th.isHighImpedance() && th.resistance > 1e-12) {
            double current = (ut - th.voltage) / th.resistance;
            double power = current * ut;
            double pMax = tier.nominalPowerW() * MAX_POWER_OVERLOAD_FACTOR;
            if (power > pMax) {
                double disc = Math.max(0.0, th.voltage * th.voltage + 4.0 * pMax * th.resistance);
                ut = (Math.sqrt(disc) + th.voltage) / 2.0;
                ut = Math.min(ut, targetU);
                if (!Double.isFinite(ut)) {
                    ut = 0.0;
                }
                if (ut < th.voltage) {
                    ut = th.voltage;
                }
            }
        }

        voltageSource.setVoltage(Double.isFinite(ut) ? Math.max(0.0, ut) : 0.0);
    }

    private void stepThermal(double dtSeconds) {
        if (dtSeconds <= 0.0) {
            return;
        }
        lastEfficiency = computeCarnotEfficiency(warmLoad.getTemperature(), coolLoad.getTemperature());
        double rawPower = voltageSource.getPower();
        double pOut = Double.isFinite(rawPower) ? Math.max(0.0, rawPower) : 0.0;
        lastElectricalPowerW = pOut;

        double pIn = tier.lookupInputThermalPowerBeforeCarnot(pOut) / lastEfficiency;
        if (!Double.isFinite(pIn) || pIn < 0.0) {
            pIn = 0.0;
        }
        // Cap per-step heat extraction so warmLoad cannot invert past coolLoad in a single explicit step.
        double deltaT = warmLoad.getTemperature() - coolLoad.getTemperature();
        if (deltaT <= 0.0) {
            pIn = 0.0;
        } else {
            double maxSafePower = 0.5 * deltaT * warmLoad.heatCapacity / dtSeconds;
            if (pIn > maxSafePower) {
                pIn = maxSafePower;
            }
        }

        lastThermalTransferW = pIn;
        if (pIn > 0.0) {
            warmLoad.movePowerTo(-pIn);
            coolLoad.movePowerTo(pIn);
        }
    }

    private void stepWatchdogs(double dtSeconds) {
        if (destroyed) {
            return;
        }
        boolean thermalTripped = thermalWatchdog.process(dtSeconds);
        boolean voltageTripped = voltageWatchdog.process(dtSeconds);
        if (thermalTripped || voltageTripped) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    public HeatTurbineTier getTier() {
        return tier;
    }

    public ElectricalLoad getInputLoad() {
        return inputLoad;
    }

    public ElectricalLoad getPositiveLoad() {
        return positiveLoad;
    }

    public VoltageSource getVoltageSource() {
        return voltageSource;
    }

    public ThermalLoad getWarmLoad() {
        return warmLoad;
    }

    public ThermalLoad getCoolLoad() {
        return coolLoad;
    }

    public double getWarmTempRelC() {
        return warmLoad.getTemperature();
    }

    public double getCoolTempRelC() {
        return coolLoad.getTemperature();
    }

    public void setWarmTempRelC(double relC) {
        if (Double.isFinite(relC)) {
            warmLoad.temperatureCelsius = relC;
        }
    }

    public void setCoolTempRelC(double relC) {
        if (Double.isFinite(relC)) {
            coolLoad.temperatureCelsius = relC;
        }
    }

    public double getDeltaTC() {
        return warmLoad.getTemperature() - coolLoad.getTemperature();
    }

    public double getOutputVoltageV() {
        return positiveLoad.getVoltage();
    }

    public double getLastElectricalPowerW() {
        return lastElectricalPowerW;
    }

    public double getLastThermalTransferW() {
        return lastThermalTransferW;
    }

    public double getLastEfficiency() {
        return lastEfficiency;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }
}
