package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.ThermalLoadInitializer;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.heater.ElectricalLoadHeatThermalLoad;
import mods.eln.sim.mna.SubSystem;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.misc.IRootSystemPreStepProcess;

/**
 * Pure-Java 17 core logic for the Mechanical Dynamo Generator.
 * <p>
 * Converts rotational kinetic energy from a {@link ShaftNetwork} into electrical power via
 * a {@link VoltageSource} + {@link Resistor} + {@link ElectricalLoad}s using Thevenin matching,
 * with efficiency losses dissipated into a {@link ThermalLoad} monitored by {@link ThermalWatchdog}.
 */
public class MechanicalGeneratorCore {
    public static final double DEFAULT_NOMINAL_RADS = 100.0;
    public static final double DEFAULT_NOMINAL_VOLTAGE = 200.0;
    public static final double DEFAULT_NOMINAL_POWER = 2000.0;
    public static final double DEFAULT_POWER_OUT_PER_DELTA_U = 100.0;
    public static final double DEFAULT_EFFICIENCY = 0.95;
    public static final double DEFAULT_PORT_SERIAL_RESISTANCE = 0.025;

    private final double nominalRads;
    private final double nominalVoltage;
    private final double nominalPower;
    private final double powerOutPerDeltaU;
    private final double efficiency;

    private final ElectricalLoad inputLoad = new ElectricalLoad();
    private final ElectricalLoad positiveLoad = new ElectricalLoad();
    private final Resistor inputToPositiveResistor;
    private final Resistor pullDownInput;
    private final VoltageSource electricalPowerSource;

    private final ThermalLoad thermalLoad;
    private final ElectricalLoadHeatThermalLoad heater;
    private ThermalWatchdog thermalWatchdog;

    private static final IDestructible NOOP_DESTRUCTIBLE = new IDestructible() {
        @Override
        public void destruct() {
        }

        @Override
        public String describe() {
            return "MechanicalGenerator(noop)";
        }
    };

    private ShaftNetwork shaft;
    private IDestructible destructible = NOOP_DESTRUCTIBLE;

    private double temperatureC = PhysicalConstant.ambientTemperatureCelsius;
    private double lastPowerW = 0.0;
    private double accumulatedLossEnergyJ = 0.0;

    private final GeneratorElectricalProcess electricalProcess = new GeneratorElectricalProcess();
    private final GeneratorShaftProcess shaftProcess = new GeneratorShaftProcess();
    private final IProcess thermalLossProcess = this::processThermalLosses;

    public MechanicalGeneratorCore() {
        this(DEFAULT_NOMINAL_RADS, DEFAULT_NOMINAL_VOLTAGE, DEFAULT_NOMINAL_POWER,
                DEFAULT_POWER_OUT_PER_DELTA_U, DEFAULT_EFFICIENCY);
    }

    public MechanicalGeneratorCore(
            double nominalRads,
            double nominalVoltage,
            double nominalPower,
            double powerOutPerDeltaU,
            double efficiency
    ) {
        this.nominalRads = nominalRads;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.powerOutPerDeltaU = powerOutPerDeltaU;
        this.efficiency = efficiency;

        this.inputLoad.setSerialResistance(DEFAULT_PORT_SERIAL_RESISTANCE);
        this.positiveLoad.setSerialResistance(DEFAULT_PORT_SERIAL_RESISTANCE);
        this.inputToPositiveResistor = new Resistor(inputLoad, positiveLoad).setResistance(DEFAULT_PORT_SERIAL_RESISTANCE * 2.0);
        this.pullDownInput = new Resistor(inputLoad, null).pullDown();
        this.electricalPowerSource = new VoltageSource("MechanicalGenerator", positiveLoad, null);

        double maxLossPower = Math.max(1.0, nominalPower * (1.0 - efficiency));
        ThermalLoadInitializer.ThermalParams thermalParams = ThermalLoadInitializer.fromDissipation(
                maxLossPower,
                130.0,
                30.0,
                0.5,
                86.67
        );
        this.thermalLoad = new ThermalLoad(
                0.0,
                1.0 / thermalParams.coolingFactor(),
                1.0 / thermalParams.thermalConductance(),
                thermalParams.thermalMass()
        );
        this.thermalLoad.setAsSlow();
        this.heater = new ElectricalLoadHeatThermalLoad(inputLoad, thermalLoad)
                .limitTemperatureRate(thermalParams.maxSelfHeatingRateCPerSec());

        double timeoutReset = Math.max(1.0, thermalParams.maxTemperatureC() - PhysicalConstant.ambientTemperatureCelsius);
        this.thermalWatchdog = new ThermalWatchdog(this::getTemperatureC)
                .setTemperatureLimits(thermalParams.maxTemperatureC(), PhysicalConstant.minTemperatureCelsius, timeoutReset);
        this.thermalWatchdog.setDestroys(destructible);
    }

    /**
     * Linear proportion {@code rads -> targetU}: {@code 0 V} at {@code 0 rad/s},
     * {@code nominalVoltage} at {@code nominalRads}.
     */
    public double computeTargetVoltage(double rads) {
        if (!Double.isFinite(rads) || rads <= 0.0 || nominalRads <= 0.0) {
            return 0.0;
        }
        return (rads / nominalRads) * nominalVoltage;
    }

    public void setShaft(ShaftNetwork shaft) {
        this.shaft = shaft;
    }

    public ShaftNetwork getShaft() {
        return shaft;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible != null ? destructible : NOOP_DESTRUCTIBLE;
        if (thermalWatchdog != null) {
            thermalWatchdog.setDestroys(this.destructible);
        }
    }

    public void attachToSimulator(Simulator sim) {
        accumulatedLossEnergyJ = 0.0;
        sim.addElectricalLoad(inputLoad);
        sim.addElectricalLoad(positiveLoad);
        sim.addElectricalComponent(inputToPositiveResistor);
        sim.addElectricalComponent(pullDownInput);
        sim.addElectricalComponent(electricalPowerSource);
        sim.addThermalLoad(thermalLoad);
        sim.addThermalSlowProcess(heater);
        sim.addThermalSlowProcess(thermalLossProcess);
        sim.addElectricalProcess(shaftProcess);
        sim.mna.addProcess(electricalProcess);
    }

    public void detachFromSimulator(Simulator sim) {
        if (sim.mna != null) {
            sim.mna.removeProcess(electricalProcess);
        }
        sim.removeElectricalProcess(shaftProcess);
        sim.removeThermalSlowProcess(thermalLossProcess);
        sim.removeThermalSlowProcess(heater);
        sim.removeThermalLoad(thermalLoad);
        sim.removeElectricalComponent(electricalPowerSource);
        sim.removeElectricalComponent(pullDownInput);
        sim.removeElectricalComponent(inputToPositiveResistor);
        sim.removeElectricalLoad(positiveLoad);
        sim.removeElectricalLoad(inputLoad);
        accumulatedLossEnergyJ = 0.0;
    }

    public void postSimulatorStep(double dtSeconds) {
        temperatureC = PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
        if (thermalWatchdog != null) {
            thermalWatchdog.process(dtSeconds);
        }
    }

    public ElectricalLoad getInputLoad() {
        return inputLoad;
    }

    public ElectricalLoad getPositiveLoad() {
        return positiveLoad;
    }

    public VoltageSource getElectricalPowerSource() {
        return electricalPowerSource;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ThermalWatchdog getThermalWatchdog() {
        return thermalWatchdog;
    }

    public double getVoltage() {
        return inputLoad.getVoltage();
    }

    public double getSourceVoltage() {
        return electricalPowerSource.getVoltage();
    }

    public double getCurrent() {
        return electricalPowerSource.getCurrent();
    }

    public double getPower() {
        return lastPowerW;
    }

    public double getTemperatureC() {
        return temperatureC;
    }

    public double getEfficiency() {
        return efficiency;
    }

    public double getNominalRads() {
        return nominalRads;
    }

    public double getNominalVoltage() {
        return nominalVoltage;
    }

    public double getNominalPower() {
        return nominalPower;
    }

    public void setRelativeTemperatureC(double relativeTempC) {
        if (Double.isFinite(relativeTempC)) {
            thermalLoad.temperatureCelsius = relativeTempC;
            temperatureC = PhysicalConstant.ambientTemperatureCelsius + relativeTempC;
        }
    }

    private final class GeneratorElectricalProcess implements IProcess, IRootSystemPreStepProcess {
        @Override
        public void process(double time) {
            double rads = shaft != null ? shaft.getRads() : 0.0;
            double targetU = computeTargetVoltage(rads);

            SubSystem subSystem = positiveLoad.getSubSystem();
            if (subSystem == null) {
                electricalPowerSource.setVoltage(targetU);
                return;
            }

            SubSystem.Thevenin th = subSystem.getTh(positiveLoad, electricalPowerSource);
            double ut;
            if (targetU < th.voltage) {
                ut = th.voltage * 0.999 + targetU * 0.001;
            } else if (th.isHighImpedance()) {
                ut = targetU;
            } else {
                double a = 1.0 / th.resistance;
                double b = powerOutPerDeltaU - th.voltage / th.resistance;
                double c = -powerOutPerDeltaU * targetU;
                double disc = b * b - 4.0 * a * c;
                ut = disc >= 0.0 ? (-b + Math.sqrt(disc)) / (2.0 * a) : targetU;
            }

            if (!Double.isFinite(ut)) {
                ut = 0.0;
            }
            electricalPowerSource.setVoltage(ut);
        }

        @Override
        public void rootSystemPreStepProcess() {
            process(0.0);
        }
    }

    private void processThermalLosses(double dt) {
        if (dt <= 0.0 || !Double.isFinite(dt)) {
            accumulatedLossEnergyJ = 0.0;
            return;
        }
        if (accumulatedLossEnergyJ > 0.0 && Double.isFinite(accumulatedLossEnergyJ)) {
            thermalLoad.movePowerTo(accumulatedLossEnergyJ / dt);
        }
        accumulatedLossEnergyJ = 0.0;
    }

    private final class GeneratorShaftProcess implements IProcess {
        @Override
        public void process(double time) {
            double p = electricalPowerSource.getPower();
            if (!Double.isFinite(p)) {
                p = 0.0;
            }
            lastPowerW = p;

            if (shaft == null || time <= 0.0 || !Double.isFinite(time)) {
                return;
            }

            double eta = Math.max(1e-6, Math.min(1.0, efficiency));
            double electricalEnergy = p * time;
            double mechanicalEnergy;
            double lossEnergy;
            if (electricalEnergy >= 0.0) {
                mechanicalEnergy = electricalEnergy / eta;
                lossEnergy = mechanicalEnergy - electricalEnergy;
            } else {
                double consumedElectrical = -electricalEnergy;
                mechanicalEnergy = -(consumedElectrical * eta);
                lossEnergy = consumedElectrical * (1.0 - eta);
            }

            double dragEnergy = ShaftNetwork.DEFAULT_DRAG * Math.max(shaft.getRads(), 1.0) * (time / 0.05);
            if (shaft.getRads() > 0.0 || mechanicalEnergy < 0.0) {
                shaft.setEnergy(Math.max(0.0, shaft.getEnergy() - (mechanicalEnergy + dragEnergy)));
            }

            if (lossEnergy > 0.0 && Double.isFinite(lossEnergy)) {
                accumulatedLossEnergyJ += lossEnergy;
            }
        }
    }
}
