package mods.eln.thermal;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.mna.component.Resistor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.DoubleSupplier;

/**
 * Pure-Java 17 physical core for the Thermal Heat Exchanger ({@code transparentnode/ThermalHeatExchanger.kt} in 1.7.10).
 * <p>
 * Converts input fluids into output fluids (or evaporative cooling) while absorbing or releasing heat
 * on its slow {@link ThermalLoad}:
 * <ul>
 *     <li>Negative {@code joulesPerMb}: fluid absorbs heat (cools the thermal network, e.g. {@code minecraft:water}
 *         above {@code 80 °C} rel = {@code 100 °C} abs).</li>
 *     <li>Positive {@code joulesPerMb}: fluid releases heat (heats the thermal network, e.g. {@code minecraft:lava}
 *         below {@code 600 °C} rel).</li>
 *     <li>Supports full-rate local mode (default) or external {@code 0–5 V} proportional signal control.</li>
 * </ul>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing with {@link Simulator}.
 */
public class ThermalHeatExchangerCore {
    public static final int TANK_CAPACITY_MB = 1000;
    public static final double WARM_LIMIT_REL_C = 780.0;
    public static final double COOL_LIMIT_REL_C = -100.0;
    public static final double THERMAL_CAPACITY_J_PER_K = 100.0;
    public static final double THERMAL_RP_K_PER_W = 0.5;
    public static final double THERMAL_RS_K_PER_W = 0.002;
    public static final double EXTERNAL_SIGNAL_NOMINAL_V = 5.0;
    public static final double SIGNAL_PORT_SERIES_RESISTANCE_OHM = 0.0125;

    public static final String FLUID_WATER = "minecraft:water";
    public static final String FLUID_LAVA = "minecraft:lava";
    public static final String FLUID_COLD_WATER = "eln:cold_water";
    public static final String FLUID_HOT_WATER = "eln:hot_water";

    /**
     * Pure-Java fluid thermal conversion rule.
     *
     * @param inputFluidId       fluid registry ID (e.g. {@code "minecraft:water"})
     * @param outputFluidId      output fluid ID, or {@code null} if vented/consumed (e.g. boiling water)
     * @param joulesPerMb        thermal energy transferred to {@link ThermalLoad} per mB of input
     *                           (negative = absorbs heat / cools, positive = releases heat / warms)
     * @param maxMbInputPerTick  maximum input fluid processed per tick (20 Hz)
     * @param outputRatio        output mB per input mB (ignored when {@code outputFluidId == null})
     * @param minTempRelC        minimum relative temperature to run, or {@code null} for no lower bound
     * @param maxTempRelC        maximum relative temperature to run, or {@code null} for no upper bound
     */
    public record ThermalFluidPair(
            String inputFluidId,
            @Nullable String outputFluidId,
            double joulesPerMb,
            int maxMbInputPerTick,
            double outputRatio,
            @Nullable Double minTempRelC,
            @Nullable Double maxTempRelC
    ) {
        public ThermalFluidPair {
            Objects.requireNonNull(inputFluidId, "inputFluidId");
            if (maxMbInputPerTick <= 0) {
                throw new IllegalArgumentException("maxMbInputPerTick must be positive");
            }
            if (!Double.isFinite(joulesPerMb)) {
                throw new IllegalArgumentException("joulesPerMb must be finite");
            }
            if (outputFluidId != null && (!Double.isFinite(outputRatio) || outputRatio <= 0.0)) {
                throw new IllegalArgumentException("outputRatio must be positive when outputFluidId is set");
            }
        }
    }

    /**
     * Built-in vanilla fluid pairings so the Thermal Heat Exchanger works immediately out of the box
     * before modded/ELN fluid pairs are registered.
     */
    public static List<ThermalFluidPair> defaultPairs() {
        return List.of(
                // Water boiling: absorbs 200 J/mB at >= 80 °C rel (100 °C abs), up to 20 mB/tick (80 kW max cooling)
                new ThermalFluidPair(FLUID_WATER, null, -200.0, 20, 1.0, 80.0, null),
                // Cold water heating -> Hot water: absorbs 188 J/mB at >= 40 °C rel, up to 20 mB/tick (75.2 kW max cooling)
                new ThermalFluidPair(FLUID_COLD_WATER, FLUID_HOT_WATER, -188.0, 20, 1.0, 40.0, null),
                // Hot water cooling -> Cold water: releases 188 J/mB at <= 20 °C rel, up to 20 mB/tick
                new ThermalFluidPair(FLUID_HOT_WATER, FLUID_COLD_WATER, 188.0, 20, 1.0, null, 20.0),
                // Lava cooling: releases 250 J/mB at <= 600 °C rel, up to 4 mB/tick (20 kW max heating)
                new ThermalFluidPair(FLUID_LAVA, null, 250.0, 4, 1.0, null, 600.0)
        );
    }

    private final List<ThermalFluidPair> pairs = new ArrayList<>();
    private final ThermalLoad thermalLoad = new ThermalLoad();
    private final ElectricalLoad electricalControlLoad = new ElectricalLoad();
    private final Resistor controlPullDown;
    private final ThermalWatchdog thermalWatchdog;

    private final IProcess thermalStepProcess;
    private final IProcess slowWatchdogProcess;

    @Nullable
    private String inputFluidId = null;
    private int inputMb = 0;
    @Nullable
    private String outputFluidId = null;
    private int outputMb = 0;

    private boolean controlExternal = false;
    private int lastInputMbPerTick = 0;
    private int lastOutputMbPerTick = 0;
    private double lastThermalPowerW = 0.0;

    private IDestructible destructible;
    private Simulator attachedSimulator;
    private boolean destroyed = false;

    public ThermalHeatExchangerCore() {
        this(defaultPairs(), null);
    }

    public ThermalHeatExchangerCore(List<ThermalFluidPair> initialPairs, @Nullable DoubleSupplier watchdogRandomSupplier) {
        if (initialPairs != null) {
            this.pairs.addAll(initialPairs);
        }
        this.thermalLoad.set(THERMAL_RS_K_PER_W, THERMAL_RP_K_PER_W, THERMAL_CAPACITY_J_PER_K);
        this.thermalLoad.setAsSlow();

        this.electricalControlLoad.setSerialResistance(SIGNAL_PORT_SERIES_RESISTANCE_OHM);
        this.controlPullDown = new Resistor(electricalControlLoad, null).pullDown();

        this.thermalWatchdog = watchdogRandomSupplier != null
                ? new ThermalWatchdog(thermalLoad::getTemperature, watchdogRandomSupplier)
                : new ThermalWatchdog(thermalLoad::getTemperature);
        this.thermalWatchdog.setTemperatureLimits(WARM_LIMIT_REL_C, COOL_LIMIT_REL_C);

        this.thermalStepProcess = this::stepThermalExchange;
        this.slowWatchdogProcess = this::stepWatchdog;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.checkThermalLoad(THERMAL_RS_K_PER_W, THERMAL_RP_K_PER_W, THERMAL_CAPACITY_J_PER_K);
        simulator.addThermalLoad(thermalLoad);
        simulator.addElectricalLoad(electricalControlLoad);
        simulator.addElectricalComponent(controlPullDown);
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
        target.removeElectricalComponent(controlPullDown);
        target.removeElectricalLoad(electricalControlLoad);
        target.removeThermalLoad(thermalLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public double getControlFactor() {
        if (!controlExternal) {
            return 1.0;
        }
        double ratio = electricalControlLoad.getVoltage() / EXTERNAL_SIGNAL_NOMINAL_V;
        if (!Double.isFinite(ratio)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, ratio));
    }

    private void stepThermalExchange(double dtSeconds) {
        lastInputMbPerTick = 0;
        lastOutputMbPerTick = 0;
        lastThermalPowerW = 0.0;

        if (dtSeconds <= 0.0 || inputFluidId == null || inputMb <= 0) {
            return;
        }

        ThermalFluidPair pair = findPairForInput(inputFluidId);
        if (pair == null) {
            return;
        }

        double tempRel = thermalLoad.getTemperature();
        if (pair.minTempRelC() != null && tempRel < pair.minTempRelC()) {
            return;
        }
        if (pair.maxTempRelC() != null && tempRel > pair.maxTempRelC()) {
            return;
        }

        double ctrl = getControlFactor();
        int desiredInput = (int) Math.floor(pair.maxMbInputPerTick() * ctrl);
        if (desiredInput <= 0) {
            return;
        }

        int movableInput = Math.min(desiredInput, inputMb);
        int producedOutput = 0;

        if (pair.outputFluidId() != null) {
            if (outputFluidId != null && !outputFluidId.equals(pair.outputFluidId()) && outputMb > 0) {
                return;
            }
            int freeOut = TANK_CAPACITY_MB - outputMb;
            if (freeOut <= 0) {
                return;
            }
            int maxInputByOut = (int) Math.floor(freeOut / pair.outputRatio());
            movableInput = Math.min(movableInput, maxInputByOut);
            if (movableInput <= 0) {
                return;
            }
            producedOutput = (int) Math.floor(movableInput * pair.outputRatio());
        }

        // Prevent single-step cooling overshoot below minTempRelC or cryogenic floor
        double rawEnergyJ = movableInput * pair.joulesPerMb();
        if (rawEnergyJ < 0.0) {
            double floorTemp = pair.minTempRelC() != null ? pair.minTempRelC() : 0.0;
            double availableThermalEnergyJ = Math.max(0.0, (tempRel - floorTemp) * thermalLoad.heatCapacity);
            double absEnergyPerMb = Math.abs(pair.joulesPerMb());
            if (absEnergyPerMb > 1e-9) {
                int maxSafeMb = (int) Math.floor(availableThermalEnergyJ / absEnergyPerMb);
                movableInput = Math.min(movableInput, Math.max(0, maxSafeMb));
                if (movableInput <= 0) {
                    return;
                }
                if (pair.outputFluidId() != null) {
                    producedOutput = (int) Math.floor(movableInput * pair.outputRatio());
                }
                rawEnergyJ = movableInput * pair.joulesPerMb();
            }
        }

        inputMb -= movableInput;
        if (inputMb <= 0) {
            inputMb = 0;
            inputFluidId = null;
        }
        if (pair.outputFluidId() != null && producedOutput > 0) {
            outputFluidId = pair.outputFluidId();
            outputMb = Math.min(TANK_CAPACITY_MB, outputMb + producedOutput);
        }

        lastInputMbPerTick = movableInput;
        lastOutputMbPerTick = producedOutput;
        double powerW = rawEnergyJ / dtSeconds;
        lastThermalPowerW = powerW;
        thermalLoad.movePowerTo(powerW);
    }

    private void stepWatchdog(double dtSeconds) {
        if (destroyed) {
            return;
        }
        if (thermalWatchdog.process(dtSeconds)) {
            destroyed = true;
            if (attachedSimulator != null && destructible != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
        }
    }

    @Nullable
    public ThermalFluidPair findPairForInput(@Nullable String fluidId) {
        if (fluidId == null) {
            return null;
        }
        for (ThermalFluidPair pair : pairs) {
            if (pair.inputFluidId().equals(fluidId)) {
                return pair;
            }
        }
        return null;
    }

    public boolean acceptsInputFluid(@Nullable String fluidId) {
        return findPairForInput(fluidId) != null;
    }

    /**
     * Fills the input tank with {@code fluidId}.
     *
     * @return actual mB accepted ({@code 0} if unsupported fluid or tank full/mismatched)
     */
    public int fillInput(String fluidId, int amountMb, boolean simulate) {
        if (amountMb <= 0 || !acceptsInputFluid(fluidId)) {
            return 0;
        }
        if (inputFluidId != null && !inputFluidId.equals(fluidId) && inputMb > 0) {
            return 0;
        }
        int accepted = Math.min(amountMb, TANK_CAPACITY_MB - inputMb);
        if (!simulate && accepted > 0) {
            inputFluidId = fluidId;
            inputMb += accepted;
        }
        return accepted;
    }

    /**
     * Drains the output tank.
     *
     * @return actual mB drained
     */
    public int drainOutput(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || outputMb <= 0 || outputFluidId == null) {
            return 0;
        }
        int drained = Math.min(maxDrainMb, outputMb);
        if (!simulate) {
            outputMb -= drained;
            if (outputMb <= 0) {
                outputMb = 0;
                outputFluidId = null;
            }
        }
        return drained;
    }

    public void setInputTankState(@Nullable String fluidId, int amountMb) {
        if (fluidId == null || amountMb <= 0) {
            this.inputFluidId = null;
            this.inputMb = 0;
        } else {
            this.inputFluidId = fluidId;
            this.inputMb = Math.min(TANK_CAPACITY_MB, amountMb);
        }
    }

    public void setOutputTankState(@Nullable String fluidId, int amountMb) {
        if (fluidId == null || amountMb <= 0) {
            this.outputFluidId = null;
            this.outputMb = 0;
        } else {
            this.outputFluidId = fluidId;
            this.outputMb = Math.min(TANK_CAPACITY_MB, amountMb);
        }
    }

    // --- Accessors ---

    public List<ThermalFluidPair> getPairs() {
        return Collections.unmodifiableList(pairs);
    }

    public ThermalLoad getThermalLoad() {
        return thermalLoad;
    }

    public ElectricalLoad getElectricalControlLoad() {
        return electricalControlLoad;
    }

    @Nullable
    public String getInputFluidId() {
        return inputFluidId;
    }

    public int getInputMb() {
        return inputMb;
    }

    @Nullable
    public String getOutputFluidId() {
        return outputFluidId;
    }

    public int getOutputMb() {
        return outputMb;
    }

    public boolean isControlExternal() {
        return controlExternal;
    }

    public void setControlExternal(boolean controlExternal) {
        this.controlExternal = controlExternal;
    }

    public int getLastInputMbPerTick() {
        return lastInputMbPerTick;
    }

    public int getLastOutputMbPerTick() {
        return lastOutputMbPerTick;
    }

    public double getLastThermalPowerW() {
        return lastThermalPowerW;
    }

    public double getTemperatureRelC() {
        return thermalLoad.getTemperature();
    }

    public double getTemperatureAbsC() {
        return PhysicalConstant.ambientTemperatureCelsius + thermalLoad.getTemperature();
    }

    public void setTemperatureRelC(double relC) {
        if (Double.isFinite(relC)) {
            thermalLoad.temperatureCelsius = relC;
        }
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }
}
