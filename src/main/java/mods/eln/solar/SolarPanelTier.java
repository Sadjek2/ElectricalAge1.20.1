package mods.eln.solar;

/**
 * Electrical and mechanical specifications for the 4 Solar Panel variants,
 * ported 1:1 from 1.7.10 {@code TransparentNodeRegistration.registerSolarPanel}.
 */
public enum SolarPanelTier {
    SMALL(
            "solar_panel_small",
            59.0 / 4.0,
            65.0,
            0.01,
            Math.PI / 2.0,
            Math.PI / 2.0,
            false,
            0, 1, 0
    ),
    SMALL_ROTATING(
            "solar_panel_small_rotating",
            59.0 / 4.0,
            65.0,
            0.01,
            Math.PI / 4.0,
            Math.PI * 3.0 / 4.0,
            false,
            0, 1, 0
    ),
    BIG_2X3(
            "solar_panel_2x3",
            59.0 * 2.0,
            65.0 * 8.0,
            0.01,
            Math.PI / 2.0,
            Math.PI / 2.0,
            true,
            1, 1, 0
    ),
    BIG_2X3_ROTATING(
            "solar_panel_2x3_rotating",
            59.0 * 2.0,
            65.0 * 8.0,
            0.01,
            Math.PI * 3.0 / 8.0,
            Math.PI * 5.0 / 8.0,
            true,
            1, 1, 1
    );

    public final String registryName;
    public final double electricalUmax;
    public final double electricalPmax;
    public final double electricalDropFactor;
    public final double serialResistance;
    public final double maxCurrent;
    public final double alphaMin;
    public final double alphaMax;
    public final boolean canRotate;
    public final boolean multiblock;
    public final int solarOffsetX;
    public final int solarOffsetY;
    public final int solarOffsetZ;

    SolarPanelTier(
            String registryName,
            double electricalUmax,
            double electricalPmax,
            double electricalDropFactor,
            double alphaMin,
            double alphaMax,
            boolean multiblock,
            int solarOffsetX,
            int solarOffsetY,
            int solarOffsetZ
    ) {
        this.registryName = registryName;
        this.electricalUmax = electricalUmax;
        this.electricalPmax = electricalPmax;
        this.electricalDropFactor = electricalDropFactor;
        this.serialResistance = electricalUmax * electricalUmax * electricalDropFactor / electricalPmax / 2.0;
        this.maxCurrent = electricalPmax / electricalUmax * 1.5;
        this.alphaMin = alphaMin;
        this.alphaMax = alphaMax;
        this.canRotate = alphaMax != alphaMin;
        this.multiblock = multiblock;
        this.solarOffsetX = solarOffsetX;
        this.solarOffsetY = solarOffsetY;
        this.solarOffsetZ = solarOffsetZ;
    }

    public double clampAlpha(double alpha) {
        if (alpha < alphaMin) {
            return alphaMin;
        }
        if (alpha > alphaMax) {
            return alphaMax;
        }
        return alpha;
    }
}
