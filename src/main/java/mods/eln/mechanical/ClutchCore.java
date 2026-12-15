package mods.eln.mechanical;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.IProcess;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;

/**
 * Pure-Java 17 physical core for the Mechanical Clutch ({@code mechanical/Clutch.kt} in 1.7.10).
 * <p>
 * Couples two independent {@link ShaftNetwork}s ({@code leftShaft} and {@code rightShaft})
 * proportionally to an external {@code 0–5 V} electrical control signal on {@link #electricalCmdLoad}:
 * <ul>
 *     <li>When disengaged ({@code V < 0.05 V}) or worn out ({@code wear >= 1.0}), both shafts spin independently.</li>
 *     <li>While slipping, applies dynamic friction torque {@code clutching * maxDynamicTorque * (1 - 0.5 * wear)}
 *         to equalize angular velocities, wearing the clutch plate proportionally to slip speed.</li>
 *     <li>Once synchronized (or locked with {@code pinEngaged}), equalizes both shafts as a coupled inertia.</li>
 * </ul>
 * Zero Minecraft/Forge dependencies — designed for direct JUnit 5 testing.
 */
public class ClutchCore {
    public static final double SIGNAL_NOMINAL_V = 5.0;
    public static final double SIGNAL_PORT_SERIES_RESISTANCE_OHM = 0.0125;
    public static final double DEFAULT_MAX_DYNAMIC_TORQUE = 50.0;
    public static final double DEFAULT_SLIP_WEAR_RATE = 1e-5;
    public static final double ENGAGE_THRESHOLD = 0.01;
    public static final double SYNC_EPSILON_RADS = 0.05;

    private final ElectricalLoad electricalCmdLoad = new ElectricalLoad();
    private final Resistor cmdPullDown;
    private final IProcess preProcess;
    private final IProcess postProcess;

    private ShaftNetwork leftShaft = new ShaftNetwork();
    private ShaftNetwork rightShaft = new ShaftNetwork();

    private double preLeftRads = 0.0;
    private double preRightRads = 0.0;

    private double maxDynamicTorque = DEFAULT_MAX_DYNAMIC_TORQUE;
    private double slipWearRate = DEFAULT_SLIP_WEAR_RATE;
    private double wear = 0.0;
    private boolean pinEngaged = false;
    private boolean slipping = true;
    private double lastClutching = 0.0;

    private Simulator attachedSimulator;

    public ClutchCore() {
        this.electricalCmdLoad.setSerialResistance(SIGNAL_PORT_SERIES_RESISTANCE_OHM);
        this.cmdPullDown = new Resistor(electricalCmdLoad, null).pullDown();
        this.preProcess = dt -> snapshotPreVelocities();
        this.postProcess = this::stepClutch;
    }

    public void attachToSimulator(Simulator simulator) {
        if (simulator == null || attachedSimulator == simulator) {
            return;
        }
        if (attachedSimulator != null) {
            detachFromSimulator(attachedSimulator);
        }
        simulator.addElectricalLoad(electricalCmdLoad);
        simulator.addElectricalComponent(cmdPullDown);
        simulator.addSlowPreProcess(preProcess);
        simulator.addSlowPostProcess(postProcess);
        this.attachedSimulator = simulator;
    }

    public void detachFromSimulator(Simulator simulator) {
        Simulator target = simulator != null ? simulator : attachedSimulator;
        if (target == null) {
            return;
        }
        target.removeSlowPostProcess(postProcess);
        target.removeSlowPreProcess(preProcess);
        target.removeElectricalComponent(cmdPullDown);
        target.removeElectricalLoad(electricalCmdLoad);
        if (attachedSimulator == target) {
            attachedSimulator = null;
        }
    }

    public void snapshotPreVelocities() {
        preLeftRads = leftShaft != null ? leftShaft.getRads() : 0.0;
        preRightRads = rightShaft != null ? rightShaft.getRads() : 0.0;
    }

    public double getClutchingFactor() {
        double ratio = electricalCmdLoad.getVoltage() / SIGNAL_NOMINAL_V;
        if (!Double.isFinite(ratio)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, ratio));
    }

    public void stepClutch(double dtSeconds) {
        double clutching = getClutchingFactor();
        lastClutching = clutching;

        if (leftShaft == null || rightShaft == null || leftShaft == rightShaft) {
            slipping = true;
            return;
        }
        if (clutching < ENGAGE_THRESHOLD || wear >= 1.0) {
            slipping = true;
            return;
        }

        double mLeft = Math.max(1e-6, leftShaft.getMass());
        double mRight = Math.max(1e-6, rightShaft.getMass());

        if (slipping) {
            boolean leftFaster = preLeftRads >= preRightRads;
            ShaftNetwork faster = leftFaster ? leftShaft : rightShaft;
            ShaftNetwork slower = leftFaster ? rightShaft : leftShaft;
            double mFast = leftFaster ? mLeft : mRight;
            double mSlow = leftFaster ? mRight : mLeft;
            double preFast = leftFaster ? preLeftRads : preRightRads;
            double preSlow = leftFaster ? preRightRads : preLeftRads;

            double deltaR = faster.getRads() - slower.getRads();
            if (Math.abs(deltaR) <= SYNC_EPSILON_RADS) {
                double mergedW = (mFast * faster.getRads() + mSlow * slower.getRads()) / (mFast + mSlow);
                faster.setRads(mergedW);
                slower.setRads(mergedW);
                slipping = false;
                return;
            }

            double torque = clutching * maxDynamicTorque * (1.0 - 0.5 * wear);
            double nextSlow = slower.getRads() + torque / mSlow;
            double nextFast = faster.getRads() - torque / mFast;
            slower.setRads(nextSlow);
            faster.setRads(Math.max(0.0, nextFast));

            addWear(clutching * slipWearRate * Math.abs(deltaR));

            // Detect sign reversal or crossing relative to pre-step difference
            double preDiff = preFast - preSlow;
            double postDiff = faster.getRads() - slower.getRads();
            if (postDiff <= SYNC_EPSILON_RADS || (preDiff > 0.0 && postDiff <= 0.0)) {
                double mergedW = (mFast * preFast + mSlow * preSlow) / (mFast + mSlow);
                faster.setRads(mergedW);
                slower.setRads(mergedW);
                slipping = false;
            }
        } else {
            // Locked state: conserve angular momentum across both shafts
            double wL = leftShaft.getRads();
            double wR = rightShaft.getRads();
            double mergedW = (mLeft * wL + mRight * wR) / (mLeft + mRight);
            leftShaft.setRads(mergedW);
            rightShaft.setRads(mergedW);
            if (!pinEngaged && Math.abs(wL - wR) > maxDynamicTorque * clutching) {
                slipping = true;
            }
        }
    }

    private void addWear(double deltaWear) {
        if (Double.isFinite(deltaWear) && deltaWear > 0.0) {
            wear = Math.min(1.0, wear + deltaWear);
        }
    }

    // --- Accessors & Mutators ---

    public ElectricalLoad getElectricalCmdLoad() {
        return electricalCmdLoad;
    }

    public ShaftNetwork getLeftShaft() {
        return leftShaft;
    }

    public void setLeftShaft(ShaftNetwork leftShaft) {
        if (leftShaft != null) {
            this.leftShaft = leftShaft;
        }
    }

    public ShaftNetwork getRightShaft() {
        return rightShaft;
    }

    public void setRightShaft(ShaftNetwork rightShaft) {
        if (rightShaft != null) {
            this.rightShaft = rightShaft;
        }
    }

    public double getWear() {
        return wear;
    }

    public void setWear(double wear) {
        if (Double.isFinite(wear)) {
            this.wear = Math.max(0.0, Math.min(1.0, wear));
        }
    }

    public boolean isPinEngaged() {
        return pinEngaged;
    }

    public void setPinEngaged(boolean pinEngaged) {
        this.pinEngaged = pinEngaged;
    }

    public boolean isSlipping() {
        return slipping;
    }

    public double getLastClutching() {
        return lastClutching;
    }

    public double getMaxDynamicTorque() {
        return maxDynamicTorque;
    }

    public void setMaxDynamicTorque(double maxDynamicTorque) {
        if (Double.isFinite(maxDynamicTorque) && maxDynamicTorque > 0.0) {
            this.maxDynamicTorque = maxDynamicTorque;
        }
    }
}
