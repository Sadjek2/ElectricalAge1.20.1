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
import mods.eln.sim.mna.misc.MnaConst;

/**
 * Pure-Java 17 physical core for the Electrical Shaft Motor ({@code mechanical/Motor.kt} in 1.7.10).
 * <p>
 * Converts electrical power from {@link #wireLoad} into rotational kinetic energy on a {@link ShaftNetwork}
 * using a soft-start PI speed controller with current limiting, stall detection, and thermal dissipation.
 */
public class ElectricalMotorCore {
    public static final double DEFAULT_NOMINAL_RADS = 100.0;
    public static final double DEFAULT_NOMINAL_VOLTAGE = 200.0;
    public static final double DEFAULT_NOMINAL_POWER = 2000.0;
    public static final double DEFAULT_EFFICIENCY = 0.99;
    public static final double DEFAULT_PORT_SERIAL_RESISTANCE = 0.025;
    public static final double MACHINE_INTERNAL_RESISTANCE_FACTOR = 0.1;

    public static final double DRIVE_RAMP_TIME = 1.5;
    public static final double DRIVE_VOLTAGE_FILTER_TIME = 0.25;
    public static final double DRIVE_OUTPUT_FILTER_TIME = 0.1;
    public static final double DRIVE_STARTUP_SPEED_LIMIT = 20.0;
    public static final double DRIVE_STALL_DETECT_TIME = 0.75;
    public static final double DEFAULT_DRAG = 0.01;

    private static final IDestructible NOOP_DESTRUCTIBLE = new IDestructible() {
        @Override
        public void destruct() {
        }

        @Override
        public String describe() {
            return "ElectricalMotor(noop)";
        }
    };

    private final double nominalRads;
    private final double nominalVoltage;
    private final double nominalPower;
    private final double efficiency;
    private final double driveCurrentLimit;
    private final double driveSpeedKp;
    private final double driveSpeedKi;
    private final double driveStallSpeedThreshold;

    private final ElectricalLoad wireLoad = new ElectricalLoad();
    private final ElectricalLoad shaftLoad = new ElectricalLoad();
    private final Resistor wireShaftResistor;
    private final Resistor pullDownWire;
    private final VoltageSource powerSource;

    private final ThermalLoad thermalLoad;
    private final ElectricalLoadHeatThermalLoad heater;
    private final ThermalWatchdog thermalWatchdog;

    private final MotorElectricalProcess electricalProcess = new MotorElectricalProcess();
    private final IProcess shaftProcess = this::stepShaft;

    private ShaftNetwork shaft;
    private Simulator attachedSimulator;
    private IDestructible destructible = NOOP_DESTRUCTIBLE;

    private double driveSpeedTarget = 0.0;
    private double driveIntegrator = 0.0;
    private double driveCurrentRequest = 0.0;
    private double driveFilteredSupplyVoltage = 0.0;
    private double driveFilteredOutputVoltage = 0.0;
    private double driveStallTimer = 0.0;

    private double lastPowerW = 0.0;
    private double temperatureC = PhysicalConstant.ambientTemperatureCelsius;

    public ElectricalMotorCore() {
        this(DEFAULT_NOMINAL_RADS, DEFAULT_NOMINAL_VOLTAGE, DEFAULT_NOMINAL_POWER, DEFAULT_EFFICIENCY);
    }

    public ElectricalMotorCore(double nominalRads, double nominalVoltage, double nominalPower, double efficiency) {
        this.nominalRads = nominalRads;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.efficiency = efficiency;
        this.driveCurrentLimit = nominalPower / nominalVoltage;
        this.driveSpeedKp = this.driveCurrentLimit / nominalRads;
        this.driveSpeedKi = this.driveSpeedKp * 0.5;
        this.driveStallSpeedThreshold = nominalRads * 0.05;

        this.wireLoad.setSerialResistance(DEFAULT_PORT_SERIAL_RESISTANCE);
        this.shaftLoad.setSerialResistance(DEFAULT_PORT_SERIAL_RESISTANCE);
        this.wireShaftResistor = new Resistor(wireLoad, shaftLoad)
                .setResistance(DEFAULT_PORT_SERIAL_RESISTANCE * 2.0 * MACHINE_INTERNAL_RESISTANCE_FACTOR);
        this.pullDownWire = new Resistor(wireLoad, null).pullDown();
        this.powerSource = new VoltageSource("ElectricalMotor", shaftLoad, null);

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
        this.heater = new ElectricalLoadHeatThermalLoad(wireLoad, thermalLoad)
                .limitTemperatureRate(thermalParams.maxSelfHeatingRateCPerSec());
        double timeoutReset = Math.max(1.0, thermalParams.maxTemperatureC() - PhysicalConstant.ambientTemperatureCelsius);
        this.thermalWatchdog = new ThermalWatchdog(this::getTemperatureC)
                .setTemperatureLimits(thermalParams.maxTemperatureC(), PhysicalConstant.minTemperatureCelsius, timeoutReset);
        this.thermalWatchdog.setDestroys(NOOP_DESTRUCTIBLE);
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        this.attachedSimulator = simulator;
        simulator.addElectricalLoad(wireLoad);
        simulator.addElectricalLoad(shaftLoad);
        simulator.addElectricalComponent(wireShaftResistor);
        simulator.addElectricalComponent(pullDownWire);
        simulator.addElectricalComponent(powerSource);
        simulator.mna.addProcess(electricalProcess);

        simulator.addThermalLoad(thermalLoad);
        simulator.addThermalSlowProcess(heater);
        simulator.addElectricalProcess(shaftProcess);
    }

    public void detachFromSimulator(Simulator simulator) {
        if (simulator == null) {
            return;
        }
        if (simulator.mna != null) {
            simulator.mna.removeProcess(electricalProcess);
        }
        simulator.removeElectricalProcess(shaftProcess);
        simulator.removeThermalSlowProcess(heater);
        simulator.removeThermalLoad(thermalLoad);
        simulator.removeElectricalComponent(powerSource);
        simulator.removeElectricalComponent(pullDownWire);
        simulator.removeElectricalComponent(wireShaftResistor);
        simulator.removeElectricalLoad(shaftLoad);
        simulator.removeElectricalLoad(wireLoad);
        if (this.attachedSimulator == simulator) {
            this.attachedSimulator = null;
        }
    }

    public void postSimulatorStep(double dtSeconds) {
        this.temperatureC = PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
        if (thermalWatchdog != null) {
            thermalWatchdog.process(dtSeconds);
        }
    }

    private void stepShaft(double dtSeconds) {
        if (shaft == null || !Double.isFinite(dtSeconds) || dtSeconds <= 0.0) {
            return;
        }
        double p = powerSource.getPower();
        double energy = -p * dtSeconds;
        if (Double.isNaN(energy) || Double.isInfinite(energy)) {
            energy = 0.0;
        }
        if (energy < 0.0) {
            energy *= 10.0;
        }
        this.lastPowerW = energy / dtSeconds;
        energy -= DEFAULT_DRAG * Math.max(shaft.getRads(), 1.0) * dtSeconds;
        if (energy > 0.0) {
            shaft.setEnergy(Math.max(0.0, shaft.getEnergy() + energy * efficiency));
            thermalLoad.movePowerTo(energy * (1.0 - efficiency) / dtSeconds);
        } else {
            shaft.setEnergy(Math.max(0.0, shaft.getEnergy() + energy));
        }
    }

    private double radsToVoltage(double rads) {
        if (rads <= 0.0) {
            return 0.0;
        }
        return (rads / nominalRads) * nominalVoltage;
    }

    public ElectricalLoad getWireLoad() {
        return wireLoad;
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public void setShaft(ShaftNetwork shaft) {
        this.shaft = shaft;
    }

    public ShaftNetwork getShaft() {
        return shaft;
    }

    public void setDestructible(IDestructible destructible) {
        this.destructible = destructible != null ? destructible : NOOP_DESTRUCTIBLE;
        this.thermalWatchdog.setDestroys(this.destructible);
    }

    public double getLastPowerW() {
        return lastPowerW;
    }

    public double getDriveCurrentRequest() {
        return driveCurrentRequest;
    }

    public double getDriveSpeedTarget() {
        return driveSpeedTarget;
    }

    public double getTemperatureC() {
        return temperatureC;
    }

    public void setTemperatureC(double temperatureC) {
        if (!Double.isFinite(temperatureC)) {
            return;
        }
        this.temperatureC = temperatureC;
        this.thermalLoad.temperatureCelsius = temperatureC - PhysicalConstant.ambientTemperatureCelsius;
    }

    private final class MotorElectricalProcess implements IRootSystemPreStepProcess {
        @Override
        public void rootSystemPreStepProcess() {
            double currentRads = shaft != null ? shaft.getRads() : 0.0;
            double noTorqueU = radsToVoltage(currentRads);
            double dt = attachedSimulator != null ? attachedSimulator.electricalPeriod : 0.05;

            double thVoltage = noTorqueU;
            double thResistance = MnaConst.highImpedance;
            SubSystem subSystem = wireLoad.getSubSystem();
            if (subSystem != null) {
                SubSystem.Thevenin th = subSystem.getTh(wireLoad, powerSource);
                if (Double.isFinite(th.voltage) && Double.isFinite(th.resistance)) {
                    thVoltage = th.voltage;
                    thResistance = th.resistance;
                }
            }

            boolean highImpedance = thResistance > 1e8;
            boolean supplyPresent = !highImpedance && thVoltage > nominalVoltage * 0.1;
            if (!supplyPresent) {
                driveSpeedTarget = 0.0;
                driveIntegrator = 0.0;
                driveCurrentRequest = 0.0;
                driveFilteredSupplyVoltage = Math.max(0.0, thVoltage);
                driveStallTimer = 0.0;
                double idleVoltage = highImpedance ? noTorqueU : Math.max(noTorqueU, thVoltage);
                driveFilteredOutputVoltage = idleVoltage;
                powerSource.setVoltage(idleVoltage);
                return;
            }

            double rawSupplyVoltage = Math.max(0.0, thVoltage);
            if (driveFilteredSupplyVoltage <= 0.0) {
                driveFilteredSupplyVoltage = rawSupplyVoltage;
            } else {
                double alpha = Math.max(0.0, Math.min(1.0, dt / DRIVE_VOLTAGE_FILTER_TIME));
                driveFilteredSupplyVoltage += (rawSupplyVoltage - driveFilteredSupplyVoltage) * alpha;
            }

            double ratio = Math.max(0.0, Math.min(1.0, driveFilteredSupplyVoltage / nominalVoltage));
            double commandedTargetSpeed = nominalRads * ratio;
            if (currentRads < DRIVE_STARTUP_SPEED_LIMIT) {
                commandedTargetSpeed = Math.min(commandedTargetSpeed, DRIVE_STARTUP_SPEED_LIMIT);
            }
            double rampRate = nominalRads / DRIVE_RAMP_TIME;
            if (driveSpeedTarget < commandedTargetSpeed) {
                driveSpeedTarget = Math.min(commandedTargetSpeed, driveSpeedTarget + rampRate * dt);
            } else {
                driveSpeedTarget = Math.max(commandedTargetSpeed, driveSpeedTarget - rampRate * dt);
            }

            double speedError = Math.max(0.0, driveSpeedTarget - currentRads);
            double nextIntegrator = Math.max(0.0, Math.min(nominalRads * 4.0, driveIntegrator + speedError * dt));
            double requestedCurrent = Math.max(0.0, Math.min(driveCurrentLimit, driveSpeedKp * speedError + driveSpeedKi * nextIntegrator));
            double seriesResistance = thResistance + wireShaftResistor.getResistance();
            double availableCurrent = (highImpedance || seriesResistance <= 0.0)
                    ? 0.0
                    : Math.max(0.0, (thVoltage - noTorqueU) / seriesResistance);
            double effectiveCurrent = Math.min(requestedCurrent, availableCurrent);

            if (effectiveCurrent < driveCurrentLimit * 0.999) {
                driveIntegrator = nextIntegrator;
            }
            driveCurrentRequest = effectiveCurrent;

            boolean stalled = currentRads >= 0.0
                    && currentRads < driveStallSpeedThreshold
                    && effectiveCurrent >= driveCurrentLimit * 0.95;
            driveStallTimer = stalled ? (driveStallTimer + dt) : 0.0;
            if (driveStallTimer >= DRIVE_STALL_DETECT_TIME) {
                driveSpeedTarget = Math.max(0.0, currentRads);
                driveIntegrator = 0.0;
            }

            double commandedVoltage = highImpedance
                    ? noTorqueU
                    : (thVoltage - driveCurrentRequest * seriesResistance);
            if (driveFilteredOutputVoltage <= 0.0) {
                driveFilteredOutputVoltage = commandedVoltage;
            } else {
                double alpha = Math.max(0.0, Math.min(1.0, dt / DRIVE_OUTPUT_FILTER_TIME));
                driveFilteredOutputVoltage += (commandedVoltage - driveFilteredOutputVoltage) * alpha;
            }
            powerSource.setVoltage(driveFilteredOutputVoltage);
        }
    }
}
