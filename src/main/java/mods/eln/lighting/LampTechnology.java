package mods.eln.lighting;

/**
 * Lamp technology definitions ported from ElectricalAge 1.7.10 {@code LampTechnology.kt}.
 */
public enum LampTechnology {
    INCANDESCENT("incandescent", 24.0, 1.0, 0.50, 0.0, 1.00),
    CARBON("carbon", 12.0, 1.0, 0.50, 0.0, 0.75),
    FLUORESCENT("fluorescent", 168.0, 2.0, 0.75, 4.0, 0.50),
    FARMING("farming", 48.0, 4.0, 0.50, 0.0, 2.00),
    LED("led", 672.0, 2.0, 0.75, 0.0, 0.25),
    HALOGEN("halogen", 96.0, 1.0, 0.50, 0.0, 3.00);

    private final String id;
    private final double nominalLifeHours;
    private final double cropGrowthFactor;
    private final double minimalUFactor;
    private final double startupSeconds;
    private final double basePowerMultiplier;

    LampTechnology(
            String id,
            double nominalLifeHours,
            double cropGrowthFactor,
            double minimalUFactor,
            double startupSeconds,
            double basePowerMultiplier
    ) {
        this.id = id;
        this.nominalLifeHours = nominalLifeHours;
        this.cropGrowthFactor = cropGrowthFactor;
        this.minimalUFactor = minimalUFactor;
        this.startupSeconds = startupSeconds;
        this.basePowerMultiplier = basePowerMultiplier;
    }

    public String getId() {
        return id;
    }

    public double getNominalLifeHours() {
        return nominalLifeHours;
    }

    public double getCropGrowthFactor() {
        return cropGrowthFactor;
    }

    public double getMinimalUFactor() {
        return minimalUFactor;
    }

    public double getStartupSeconds() {
        return startupSeconds;
    }

    public double getBasePowerMultiplier() {
        return basePowerMultiplier;
    }
}
