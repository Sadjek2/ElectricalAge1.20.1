package mods.eln.lighting;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 core for {@code LampSocket} variants ({@code sixnode/lampsocket} in 1.7.10).
 * <p>
 * Supports both direct wired power and wireless {@link LampSupplyCore} channel power,
 * bulb insertion/aging, and fluorescent warm-up behavior.
 */
public class LampSocketCore {
    public static final double DEFAULT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double NOMINAL_MAX_VOLTAGE_V = 240.0;

    private final LampSocketVariant variant;
    private final ElectricalLoad electricalLoad = new ElectricalLoad();
    private final Resistor lampResistor;
    private final VoltageWatchdog voltageWatchdog;
    private final IProcess watchdogProcess;

    private boolean poweredByLampSupply = false;
    private String channelName = LampSupplyCore.DEFAULT_CHANNEL_NAME;
    private double fluorescentWarmup = 0.0;
    private int currentLightLevel = 0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public LampSocketCore(LampSocketVariant variant) {
        this(variant, null);
    }

    public LampSocketCore(LampSocketVariant variant, @Nullable DoubleSupplier watchdogRandomSupplier) {
        this.variant = variant;
        this.electricalLoad.setSerialResistance(DEFAULT_SERIES_RESISTANCE_OHM);
        this.lampResistor = new Resistor(electricalLoad, null);
        this.lampResistor.highImpedance();
        this.voltageWatchdog = watchdogRandomSupplier != null
                ? new VoltageWatchdog(electricalLoad::getVoltage, watchdogRandomSupplier)
                : new VoltageWatchdog(electricalLoad::getVoltage);
        this.voltageWatchdog.setNominalVoltage(NOMINAL_MAX_VOLTAGE_V);
        this.watchdogProcess = this::stepWatchdog;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(electricalLoad);
        simulator.addElectricalComponent(lampResistor);
        simulator.addSlowProcess(watchdogProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(@Nullable Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowProcess(watchdogProcess);
        target.removeElectricalComponent(lampResistor);
        target.removeElectricalLoad(electricalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public LampSocketVariant getVariant() {
        return variant;
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public boolean isPoweredByLampSupply() {
        return poweredByLampSupply;
    }

    public void setPoweredByLampSupply(boolean poweredByLampSupply) {
        this.poweredByLampSupply = poweredByLampSupply;
    }

    public String getChannelName() {
        return channelName;
    }

    public void setChannelName(@Nullable String channelName) {
        this.channelName = channelName != null ? channelName.trim() : "";
    }

    public int getCurrentLightLevel() {
        return currentLightLevel;
    }

    public record TickResult(int lightLevel, double nextLifeHours, boolean burnedOut) {
    }

    /**
     * Advances socket state for one tick and updates the MNA load resistance.
     *
     * @param bulb               installed bulb spec, or {@code null} if socket is empty
     * @param currentLifeHours   remaining bulb life in hours
     * @param wirelessVoltageV   voltage provided by a matched {@link LampSupplyCore} when {@link #poweredByLampSupply} is true
     * @param dtSeconds          elapsed seconds
     * @param flickerRandom      random sample in {@code [0, 1)} used for fluorescent startup flicker
     */
    public TickResult step(
            @Nullable LampBulbSpec bulb,
            double currentLifeHours,
            double wirelessVoltageV,
            double dtSeconds,
            double flickerRandom
    ) {
        return step(bulb, true, currentLifeHours, wirelessVoltageV, dtSeconds, flickerRandom);
    }

    /**
     * Advances socket state for one tick, requiring both a compatible bulb and an installed wire/cable.
     *
     * @param bulb               installed bulb spec, or {@code null} if socket is empty
     * @param hasCable           whether a valid wire/cable is installed in the socket
     * @param currentLifeHours   remaining bulb life in hours
     * @param wirelessVoltageV   voltage provided by a matched {@link LampSupplyCore} when {@link #poweredByLampSupply} is true
     * @param dtSeconds          elapsed seconds
     * @param flickerRandom      random sample in {@code [0, 1)} used for fluorescent startup flicker
     */
    public TickResult step(
            @Nullable LampBulbSpec bulb,
            boolean hasCable,
            double currentLifeHours,
            double wirelessVoltageV,
            double dtSeconds,
            double flickerRandom
    ) {
        if (!hasCable) {
            lampResistor.highImpedance();
            fluorescentWarmup = 0.0;
            currentLightLevel = 0;
            return new TickResult(0, Math.max(0.0, currentLifeHours), false);
        }
        if (bulb == null || !variant.accepts(bulb) || currentLifeHours <= 0.0) {
            lampResistor.highImpedance();
            fluorescentWarmup = 0.0;
            currentLightLevel = 0;
            return new TickResult(0, 0.0, false);
        }

        if (poweredByLampSupply) {
            lampResistor.highImpedance();
        } else {
            lampResistor.setResistance(bulb.getResistance());
        }

        double effectiveVoltage = poweredByLampSupply ? Math.abs(wirelessVoltageV) : Math.abs(electricalLoad.getVoltage());
        int targetLight = bulb.computeLightLevel(effectiveVoltage);

        if (bulb.getTechnology() == LampTechnology.FLUORESCENT && bulb.getTechnology().getStartupSeconds() > 0.0) {
            if (targetLight > 0) {
                fluorescentWarmup = Math.min(1.0,
                        fluorescentWarmup + (effectiveVoltage / bulb.getNominalVoltage()) * (dtSeconds / bulb.getTechnology().getStartupSeconds()));
                if (fluorescentWarmup < flickerRandom) {
                    targetLight = 0;
                }
            } else {
                fluorescentWarmup = 0.0;
            }
        } else {
            fluorescentWarmup = 1.0;
        }

        double nextLife = bulb.stepLifeHours(currentLifeHours, effectiveVoltage, dtSeconds);
        boolean burnedOut = nextLife <= 0.0;
        if (burnedOut) {
            targetLight = 0;
            lampResistor.highImpedance();
        }
        currentLightLevel = targetLight;
        return new TickResult(targetLight, nextLife, burnedOut);
    }

    private void stepWatchdog(double dtSeconds) {
        if (destroyed) {
            return;
        }
        if (voltageWatchdog.process(dtSeconds)) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }
}
