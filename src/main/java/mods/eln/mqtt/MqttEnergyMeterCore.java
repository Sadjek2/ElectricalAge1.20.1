package mods.eln.mqtt;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.ResistorSwitch;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.DoubleSupplier;

/**
 * Pure Java 17 simulation core for {@code mqtt_energy_meter} ({@code sixnode/mqttmeter} in 1.7.10).
 * Measures voltage, current, active power, and cumulative energy (Wh) across a controllable shunt,
 * and formats JSON telemetry for {@link MqttClientService}.
 */
public class MqttEnergyMeterCore {
    public static final double SHUNT_RESISTANCE_OHM = 0.01;
    public static final double SERIES_RESISTANCE_OHM = 0.005;
    public static final double DEFAULT_NOMINAL_VOLTAGE_V = 800.0;

    private final ElectricalLoad aLoad = new ElectricalLoad();
    private final ElectricalLoad bLoad = new ElectricalLoad();
    private final ResistorSwitch shunt;
    private final VoltageWatchdog watchdogA;
    private final VoltageWatchdog watchdogB;
    private final IProcess watchdogProcess;

    private String meterName = "meter_1";
    private boolean closed = true;
    private double voltageV = 0.0;
    private double currentA = 0.0;
    private double powerW = 0.0;
    private double energyWh = 0.0;
    private double publishAccumulator = 0.0;

    private @Nullable IDestructible destructible;
    private @Nullable Simulator attachedSimulator;
    private boolean destroyed = false;

    public MqttEnergyMeterCore() {
        this(null);
    }

    public MqttEnergyMeterCore(@Nullable DoubleSupplier randomSupplier) {
        aLoad.setSerialResistance(SERIES_RESISTANCE_OHM);
        bLoad.setSerialResistance(SERIES_RESISTANCE_OHM);
        shunt = new ResistorSwitch("mqtt_meter_shunt", aLoad, bLoad);
        shunt.setResistance(SHUNT_RESISTANCE_OHM);
        shunt.setState(true);

        watchdogA = randomSupplier != null
                ? new VoltageWatchdog(aLoad::getVoltage, randomSupplier)
                : new VoltageWatchdog(aLoad::getVoltage);
        watchdogB = randomSupplier != null
                ? new VoltageWatchdog(bLoad::getVoltage, randomSupplier)
                : new VoltageWatchdog(bLoad::getVoltage);
        watchdogA.setNominalVoltage(DEFAULT_NOMINAL_VOLTAGE_V);
        watchdogB.setNominalVoltage(DEFAULT_NOMINAL_VOLTAGE_V);
        watchdogProcess = this::stepWatchdogs;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(aLoad);
        simulator.addElectricalLoad(bLoad);
        simulator.addElectricalComponent(shunt);
        simulator.addSlowProcess(watchdogProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(@Nullable Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowProcess(watchdogProcess);
        target.removeElectricalComponent(shunt);
        target.removeElectricalLoad(bLoad);
        target.removeElectricalLoad(aLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public ElectricalLoad getALoad() {
        return aLoad;
    }

    public ElectricalLoad getBLoad() {
        return bLoad;
    }

    public String getMeterName() {
        return meterName;
    }

    public void setMeterName(@Nullable String meterName) {
        if (meterName == null || meterName.isBlank()) {
            this.meterName = "meter_1";
        } else {
            this.meterName = meterName.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
        }
    }

    public boolean isClosed() {
        return closed;
    }

    public void setClosed(boolean closed) {
        this.closed = closed;
        shunt.setState(closed);
    }

    public double getVoltageV() {
        return voltageV;
    }

    public double getCurrentA() {
        return currentA;
    }

    public double getPowerW() {
        return powerW;
    }

    public double getEnergyWh() {
        return energyWh;
    }

    public void setEnergyWh(double energyWh) {
        this.energyWh = Double.isFinite(energyWh) ? Math.max(0.0, energyWh) : 0.0;
    }

    public void resetEnergy() {
        this.energyWh = 0.0;
    }

    public void step(double dtSeconds) {
        double safeDt = Math.max(0.0, dtSeconds);
        voltageV = Math.abs(aLoad.getVoltage());
        currentA = closed ? Math.abs(shunt.getCurrent()) : 0.0;
        powerW = voltageV * currentA;
        energyWh += (powerW * safeDt) / 3600.0;
    }

    public boolean shouldPublish(double dtSeconds, double intervalSeconds) {
        publishAccumulator += Math.max(0.0, dtSeconds);
        double interval = Math.max(0.1, intervalSeconds);
        if (publishAccumulator >= interval) {
            publishAccumulator -= interval;
            return true;
        }
        return false;
    }

    public String buildTelemetryJson() {
        return String.format(Locale.ROOT,
                "{\"meter\":\"%s\",\"voltage\":%.2f,\"current\":%.3f,\"power\":%.2f,\"energyWh\":%.4f,\"closed\":%s}",
                meterName, voltageV, currentA, powerW, energyWh, closed);
    }

    public String getTelemetryTopic() {
        return "meters/" + meterName + "/telemetry";
    }

    public String getCommandTopic() {
        return "meters/" + meterName + "/set";
    }

    public void handleCommand(String payload) {
        if (payload == null) {
            return;
        }
        String trimmed = payload.trim().toLowerCase(Locale.ROOT);
        if ("on".equals(trimmed) || "true".equals(trimmed) || "1".equals(trimmed) || "close".equals(trimmed)) {
            setClosed(true);
        } else if ("off".equals(trimmed) || "false".equals(trimmed) || "0".equals(trimmed) || "open".equals(trimmed)) {
            setClosed(false);
        } else if ("reset".equals(trimmed)) {
            resetEnergy();
        }
    }

    private void stepWatchdogs(double dtSeconds) {
        if (destroyed) {
            return;
        }
        if (watchdogA.process(dtSeconds) || watchdogB.process(dtSeconds)) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }
}
