package mods.eln.machines;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.VoltageWatchdog;
import mods.eln.sim.mna.component.Resistor;
import org.jetbrains.annotations.Nullable;

/**
 * Pure Java 17 electrical simulation core for standard ELN processing machines
 * ({@code Macerator}, {@code Compressor}, {@code Plate Machine}, {@code Magnetizer}).
 * <p>
 * Mirrors 1.7.10 {@code ElectricalMachineElement} + {@code ElectricalStackMachineProcess}:
 * <ul>
 *   <li>Draws power through a resistive load {@code R = U_nom² / P_nom / speedUp} when a valid recipe can run.</li>
 *   <li>Switches to {@link Resistor#highImpedance()} when idle or output-blocked.</li>
 *   <li>Supports up to {@value #MAX_BOOSTERS} machine boosters: each booster multiplies speed by
 *       {@code 1.25 * 1.1 = 1.375} and efficiency by {@code 1 / 1.1}.</li>
 *   <li>Protects the node with a {@link VoltageWatchdog} at {@code nominalVoltage}.</li>
 * </ul>
 */
public class ElectricalMachineCore {
    public static final int MAX_BOOSTERS = 5;
    public static final double BOOSTER_EFFICIENCY = 1.0 / 1.1;
    public static final double BOOSTER_SPEED_UP = 1.25 / BOOSTER_EFFICIENCY;

    private final MachineVariant variant;
    private final ElectricalLoad electricalLoad;
    private final Resistor resistor;
    private final VoltageWatchdog voltageWatchdog;
    private @Nullable IDestructible destructible;
    private @Nullable Simulator attachedSimulator;
    private boolean destroyed = false;

    private int boosterCount = 0;
    private double efficiency = 1.0;
    private double speedUp = 1.0;

    private boolean processing = false;
    private double energyRequiredJ = 1.0;
    private double energyCounterJ = 0.0;
    private double lastPowerW = 0.0;

    public ElectricalMachineCore(MachineVariant variant) {
        this.variant = variant;
        this.electricalLoad = new ElectricalLoad();
        this.resistor = new Resistor(electricalLoad, null);
        this.resistor.highImpedance();
        this.voltageWatchdog = new VoltageWatchdog(electricalLoad::getVoltage)
                .setNominalVoltage(variant.tier().nominalVoltage());
    }

    public MachineVariant getVariant() {
        return variant;
    }

    public ElectricalLoad getElectricalLoad() {
        return electricalLoad;
    }

    public Resistor getResistor() {
        return resistor;
    }

    public void setDestructible(@Nullable IDestructible destructible) {
        this.destructible = destructible;
    }

    public void attachToSimulator(Simulator simulator) {
        this.attachedSimulator = simulator;
        simulator.addElectricalLoad(electricalLoad);
        simulator.addElectricalComponent(resistor);
    }

    public void detachFromSimulator(Simulator simulator) {
        simulator.removeElectricalLoad(electricalLoad);
        simulator.removeElectricalComponent(resistor);
        if (this.attachedSimulator == simulator) {
            this.attachedSimulator = null;
        }
    }

    public void setBoosterCount(int count) {
        int clamped = Math.max(0, Math.min(MAX_BOOSTERS, count));
        this.boosterCount = clamped;
        this.efficiency = Math.pow(BOOSTER_EFFICIENCY, clamped);
        this.speedUp = Math.pow(BOOSTER_SPEED_UP, clamped);
        updateResistor();
    }

    public int getBoosterCount() {
        return boosterCount;
    }

    public double getEfficiency() {
        return efficiency;
    }

    public double getSpeedUp() {
        return speedUp;
    }

    /**
     * Synchronizes whether a valid recipe can currently run and its energy requirement.
     * Resets progress when switching recipes or becoming idle.
     */
    public void configureRecipe(boolean canProcess, double recipeEnergyJ, boolean recipeChanged) {
        if (!canProcess || recipeEnergyJ <= 0.0) {
            this.processing = false;
            this.energyRequiredJ = 1.0;
            this.energyCounterJ = 0.0;
            updateResistor();
            return;
        }
        if (!this.processing || recipeChanged || Math.abs(this.energyRequiredJ - recipeEnergyJ) > 1e-6) {
            this.processing = true;
            this.energyRequiredJ = recipeEnergyJ;
            this.energyCounterJ = 0.0;
        }
        updateResistor();
    }

    private void updateResistor() {
        if (!processing) {
            resistor.highImpedance();
        } else {
            resistor.setResistance(variant.tier().nominalResistanceOhm() / speedUp);
        }
    }

    /**
     * Advances recipe energy accumulation after a simulator step and returns the number
     * of completed recipe cycles (usually 0 or 1).
     */
    public int postSimulatorStep(double dtSeconds) {
        if (!destroyed && voltageWatchdog.process(dtSeconds)) {
            destroyed = true;
            if (destructible != null && attachedSimulator != null) {
                attachedSimulator.addToDestructableSet(destructible);
            } else if (destructible != null) {
                destructible.destruct();
            }
            lastPowerW = 0.0;
            return 0;
        }
        if (!processing) {
            lastPowerW = 0.0;
            return 0;
        }
        double electricalPower = Math.max(0.0, resistor.getPower());
        double mechanicalPower = electricalPower * efficiency;
        lastPowerW = electricalPower;
        energyCounterJ += mechanicalPower * dtSeconds;
        int completed = 0;
        while (energyCounterJ >= energyRequiredJ && energyRequiredJ > 0.0) {
            energyCounterJ -= energyRequiredJ;
            completed++;
        }
        return completed;
    }

    public boolean isProcessing() {
        return processing;
    }

    public double getProgress() {
        if (!processing || energyRequiredJ <= 0.0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, energyCounterJ / energyRequiredJ));
    }

    public double getEnergyCounterJ() {
        return energyCounterJ;
    }

    public void restoreEnergyCounterJ(double value) {
        this.energyCounterJ = Math.max(0.0, value);
    }

    public double getVoltage() {
        return electricalLoad.getVoltage();
    }

    public double getCurrent() {
        return electricalLoad.getCurrent();
    }

    public double getPowerW() {
        return lastPowerW;
    }

    public double getAmbientTemperatureC() {
        return PhysicalConstant.ambientTemperatureCelsius;
    }
}
