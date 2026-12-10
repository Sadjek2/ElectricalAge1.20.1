package mods.eln.solar;

import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sim.mna.process.PowerSourceBipole;

/**
 * Pure-Java 17 simulation core for Solar Panels, ported from 1.7.10
 * {@code SolarPanelElement} + {@code SolarPannelSlowProcess}.
 * <p>
 * Models a floating-bipole power source ({@link PowerSourceBipole} driving two
 * {@link VoltageSource}s on {@code positiveLoad} and {@code negativeLoad}) whose
 * available power depends on sun elevation, panel tilt angle, weather, sky obstruction,
 * and optional Solar Tracker auto-aiming.
 */
public class SolarPanelCore {
    public static final double REFRESH_MIN_SECONDS = 0.1;
    public static final double REFRESH_MAX_SECONDS = 0.2;

    private final SolarPanelTier tier;
    private final ElectricalLoad positiveLoad = new ElectricalLoad();
    private final ElectricalLoad negativeLoad = new ElectricalLoad();
    private final VoltageSource positiveSrc = new VoltageSource("posSrc", positiveLoad, null);
    private final VoltageSource negativeSrc = new VoltageSource("negSrc", negativeLoad, null);
    private final PowerSourceBipole powerSource = new PowerSourceBipole(
            positiveLoad, negativeLoad, positiveSrc, negativeSrc
    );

    private double panelAlpha;
    private boolean hasTracker = false;
    private double timeCounter = 0.0;
    private double lastSolarAlpha = Math.PI / 2.0;
    private double lastSolarLight = 0.0;

    public SolarPanelCore(SolarPanelTier tier) {
        this.tier = tier;
        this.panelAlpha = tier.clampAlpha(Math.PI / 2.0);
        this.positiveLoad.setSerialResistance(tier.serialResistance);
        this.negativeLoad.setSerialResistance(tier.serialResistance);
        this.powerSource.setMaximumVoltage(tier.electricalUmax);
        this.powerSource.setMaximumCurrent(tier.maxCurrent);
        this.powerSource.setPower(0.0);
    }

    public void attachToSimulator(Simulator sim) {
        sim.addElectricalLoad(positiveLoad);
        sim.addElectricalLoad(negativeLoad);
        sim.addElectricalComponent(positiveSrc);
        sim.addElectricalComponent(negativeSrc);
        if (sim.mna != null) {
            sim.mna.addProcess(powerSource);
        }
    }

    public void detachFromSimulator(Simulator sim) {
        if (sim.mna != null) {
            sim.mna.removeProcess(powerSource);
        }
        sim.removeElectricalComponent(positiveSrc);
        sim.removeElectricalComponent(negativeSrc);
        sim.removeElectricalLoad(positiveLoad);
        sim.removeElectricalLoad(negativeLoad);
    }

    /**
     * Converts Minecraft celestial angle in radians (0 = noon, PI/2 = sunset, PI = midnight, 3*PI/2 = sunrise)
     * into solar elevation angle in [0, 2*PI) where [0, PI) is daytime (0 = east horizon, PI/2 = zenith, PI = west horizon).
     */
    public static double computeSolarAlpha(double celestialAngleRadians) {
        double twoPi = Math.PI * 2.0;
        double normalized = ((celestialAngleRadians % twoPi) + twoPi) % twoPi;
        if (normalized < Math.PI * 1.5) {
            return normalized + Math.PI * 0.5;
        }
        return normalized - Math.PI * 1.5;
    }

    /**
     * Computes normalized solar irradiance factor in [0.0, 1.0] and updates {@code panelAlpha}
     * if a Solar Tracker is installed.
     */
    public double computeSolarLight(
            double solarAlpha,
            boolean isRaining,
            boolean isThundering,
            double skyTransmission
    ) {
        this.lastSolarAlpha = solarAlpha;
        if (solarAlpha < 0.0 || solarAlpha >= Math.PI) {
            this.lastSolarLight = 0.0;
            return 0.0;
        }

        if (hasTracker && tier.canRotate) {
            this.panelAlpha = tier.clampAlpha(solarAlpha);
        }

        double light = Math.cos(this.panelAlpha - solarAlpha);
        if (light < 0.0) {
            light = 0.0;
        }

        if (isRaining) {
            light *= 0.5;
        }
        if (isThundering) {
            light *= 0.5;
        }

        double clampedSky = Math.max(0.0, Math.min(1.0, skyTransmission));
        light *= clampedSky;
        this.lastSolarLight = light;
        return light;
    }

    /**
     * Immediately updates irradiance and {@link PowerSourceBipole} target power.
     */
    public void updateSolar(
            double solarAlpha,
            boolean isRaining,
            boolean isThundering,
            double skyTransmission
    ) {
        double light = computeSolarLight(solarAlpha, isRaining, isThundering, skyTransmission);
        powerSource.setPower(tier.electricalPmax * light);
    }

    /**
     * Advances the randomized 0.1..0.2 s refresh timer (matching 1.7.10 {@code SolarPannelSlowProcess}).
     *
     * @return {@code true} if a refresh occurred on this step.
     */
    public boolean stepTimer(double dtSeconds, double randomUnit) {
        timeCounter -= dtSeconds;
        if (timeCounter < 0.0) {
            double clampedRand = Math.max(0.0, Math.min(1.0, randomUnit));
            timeCounter += REFRESH_MIN_SECONDS + clampedRand * (REFRESH_MAX_SECONDS - REFRESH_MIN_SECONDS);
            return true;
        }
        return false;
    }

    public SolarPanelTier getTier() {
        return tier;
    }

    public ElectricalLoad getPositiveLoad() {
        return positiveLoad;
    }

    public ElectricalLoad getNegativeLoad() {
        return negativeLoad;
    }

    public PowerSourceBipole getPowerSource() {
        return powerSource;
    }

    public double getPanelAlpha() {
        return panelAlpha;
    }

    public void setPanelAlpha(double panelAlpha) {
        this.panelAlpha = tier.clampAlpha(panelAlpha);
    }

    public boolean hasTracker() {
        return hasTracker;
    }

    public void setHasTracker(boolean hasTracker) {
        this.hasTracker = hasTracker;
    }

    public double getLastSolarAlpha() {
        return lastSolarAlpha;
    }

    public double getLastSolarLight() {
        return lastSolarLight;
    }

    public double getVoltage() {
        return positiveLoad.getVoltage() - negativeLoad.getVoltage();
    }

    public double getCurrent() {
        return positiveLoad.getCurrent();
    }

    public double getPower() {
        return powerSource.getPower();
    }
}
