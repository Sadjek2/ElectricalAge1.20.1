package mods.eln.fuse;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.ResistorSwitch;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-Java 17 simulation core for {@link ElectricalFuseHolderBlockEntity}.
 * <p>
 * Models a two-port fuse holder ({@code aLoad}, {@code bLoad}) bridged by a {@link ResistorSwitch}.
 * When an intact {@link FuseTier} is installed, the switch conducts with {@link FuseTier#getSeriesResistanceOhm()}.
 * Overcurrent ({@code |I| > I_max}) integrates a thermal overload integral in {@link Simulator#addSlowProcess(IProcess)}
 * using {@code dt} so that blow timing is invariant to electrical oversampling. When the integral reaches
 * {@link FuseTier#getBlowTimeSeconds()}, the fuse blows ({@code blown = true}) and opens the circuit to
 * {@link mods.eln.sim.mna.misc.MnaConst#highImpedance} without exploding the block.
 */
public class ElectricalFuseCore {
    public static final double PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double COOLING_RATE = 0.5;

    private ElectricalLoad aLoad;
    private ElectricalLoad bLoad;
    private ResistorSwitch fuseSwitch;
    private Resistor pullDownA;
    private Resistor pullDownB;
    private IProcess slowProcess;

    @Nullable
    private FuseTier installedTier;
    private boolean blown = false;
    private double overloadIntegral = 0.0;

    private double aVoltage = 0.0;
    private double bVoltage = 0.0;
    private double current = 0.0;

    @Nullable
    private Runnable onStateChanged;

    public void setOnStateChanged(@Nullable Runnable onStateChanged) {
        this.onStateChanged = onStateChanged;
    }

    /**
     * Registers loads, fuse switch, pull-downs, and the tick-rate overload process into {@code sim}.
     */
    public void attachToSimulator(Simulator sim) {
        aLoad = new ElectricalLoad();
        aLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        aLoad.setVoltage(aVoltage);

        bLoad = new ElectricalLoad();
        bLoad.setSerialResistance(PORT_SERIES_RESISTANCE_OHM);
        bLoad.setVoltage(bVoltage);

        fuseSwitch = new ResistorSwitch("fuse", aLoad, bLoad);
        refreshSwitchResistor();

        pullDownA = new Resistor(aLoad, null).pullDown();
        pullDownB = new Resistor(bLoad, null).pullDown();
        slowProcess = this::slowStep;

        sim.addElectricalLoad(aLoad);
        sim.addElectricalLoad(bLoad);
        sim.addElectricalComponent(fuseSwitch);
        sim.addElectricalComponent(pullDownA);
        sim.addElectricalComponent(pullDownB);
        sim.addSlowProcess(slowProcess);
    }

    /**
     * Unregisters all owned loads, components, and processes from {@code sim}.
     */
    public void detachFromSimulator(Simulator sim) {
        if (slowProcess != null) {
            sim.removeSlowProcess(slowProcess);
        }
        if (fuseSwitch != null) {
            sim.removeElectricalComponent(fuseSwitch);
        }
        if (pullDownA != null) {
            sim.removeElectricalComponent(pullDownA);
        }
        if (pullDownB != null) {
            sim.removeElectricalComponent(pullDownB);
        }
        if (aLoad != null) {
            sim.removeElectricalLoad(aLoad);
        }
        if (bLoad != null) {
            sim.removeElectricalLoad(bLoad);
        }
        slowProcess = null;
        fuseSwitch = null;
        pullDownA = null;
        pullDownB = null;
        aLoad = null;
        bLoad = null;
    }

    /**
     * Integrates overcurrent once per simulation tick ({@code dt} from {@code slowProcessList}),
     * making blow time independent of electrical oversampling.
     */
    public void slowStep(double dt) {
        if (dt <= 0.0 || !Double.isFinite(dt)) {
            return;
        }
        if (installedTier == null || blown) {
            overloadIntegral = 0.0;
            return;
        }

        double currentAbs = Math.abs(aLoad != null ? aLoad.getCurrent() : current);
        double maxCurrent = installedTier.getMaxCurrentA();

        if (currentAbs > maxCurrent) {
            double ratio = currentAbs / maxCurrent;
            double excessFactor = ratio * ratio - 1.0;
            overloadIntegral += excessFactor * dt;
            if (overloadIntegral >= installedTier.getBlowTimeSeconds()) {
                blown = true;
                overloadIntegral = 0.0;
                refreshSwitchResistor();
                notifyStateChanged();
            }
        } else {
            overloadIntegral = Math.max(0.0, overloadIntegral - dt * COOLING_RATE);
        }
    }

    /**
     * Caches port voltages and current after {@link Simulator#step()}.
     */
    public void postSimulatorStep(double dtSeconds) {
        if (aLoad != null) {
            aVoltage = aLoad.getVoltage();
            current = aLoad.getCurrent();
        }
        if (bLoad != null) {
            bVoltage = bLoad.getVoltage();
        }
    }

    /**
     * Installs an intact fuse of the given {@code tier}, resetting any blown state and overload integral.
     */
    public void installFuse(@Nullable FuseTier tier) {
        this.installedTier = tier;
        this.blown = false;
        this.overloadIntegral = 0.0;
        refreshSwitchResistor();
        notifyStateChanged();
    }

    /**
     * Removes any installed fuse (intact or blown) and opens the circuit.
     */
    public void removeFuse() {
        this.installedTier = null;
        this.blown = false;
        this.overloadIntegral = 0.0;
        refreshSwitchResistor();
        notifyStateChanged();
    }

    /**
     * Restores persisted state (e.g. from NBT) without triggering change notifications.
     */
    public void restoreState(
            @Nullable FuseTier tier,
            boolean blown,
            double overloadIntegral,
            double aVoltage,
            double bVoltage
    ) {
        this.installedTier = tier;
        this.blown = tier != null && blown;
        this.overloadIntegral = Math.max(0.0, Double.isFinite(overloadIntegral) ? overloadIntegral : 0.0);
        this.aVoltage = Double.isFinite(aVoltage) ? aVoltage : 0.0;
        this.bVoltage = Double.isFinite(bVoltage) ? bVoltage : 0.0;
        if (aLoad != null) {
            aLoad.setVoltage(this.aVoltage);
        }
        if (bLoad != null) {
            bLoad.setVoltage(this.bVoltage);
        }
        refreshSwitchResistor();
    }

    private void refreshSwitchResistor() {
        if (fuseSwitch == null) {
            return;
        }
        if (installedTier != null && !blown) {
            fuseSwitch.setResistance(installedTier.getSeriesResistanceOhm());
            fuseSwitch.setState(true);
        } else {
            fuseSwitch.setState(false);
        }
    }

    private void notifyStateChanged() {
        if (onStateChanged != null) {
            onStateChanged.run();
        }
    }

    @Nullable
    public FuseTier getInstalledTier() {
        return installedTier;
    }

    public boolean isBlown() {
        return blown;
    }

    public boolean isConducting() {
        return installedTier != null && !blown;
    }

    public double getOverloadIntegral() {
        return overloadIntegral;
    }

    @Nullable
    public ElectricalLoad getALoad() {
        return aLoad;
    }

    @Nullable
    public ElectricalLoad getBLoad() {
        return bLoad;
    }

    public double getAVoltage() {
        return aLoad != null ? aLoad.getVoltage() : aVoltage;
    }

    public double getBVoltage() {
        return bLoad != null ? bLoad.getVoltage() : bVoltage;
    }

    public double getCurrent() {
        return aLoad != null ? aLoad.getCurrent() : current;
    }
}
