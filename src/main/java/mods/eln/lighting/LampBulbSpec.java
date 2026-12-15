package mods.eln.lighting;

/**
 * Specific lamp bulb types ported from {@code LampDescriptor.kt} and {@code LampTechnology.kt}.
 */
public enum LampBulbSpec {
    INCANDESCENT_50V("incandescent_lamp_50v", LampTechnology.INCANDESCENT, 50.0, 60.0, 14),
    CARBON_50V("carbon_lamp_50v", LampTechnology.CARBON, 50.0, 45.0, 14),
    FLUORESCENT_50V("fluorescent_lamp_50v", LampTechnology.FLUORESCENT, 50.0, 30.0, 14),
    FARMING_50V("farming_lamp_50v", LampTechnology.FARMING, 50.0, 120.0, 14),
    LED_50V("led_lamp_50v", LampTechnology.LED, 50.0, 15.0, 14),
    HALOGEN_200V("halogen_lamp_200v", LampTechnology.HALOGEN, 200.0, 270.0, 15);

    private final String id;
    private final LampTechnology technology;
    private final double nominalVoltage;
    private final double nominalPower;
    private final double resistance;
    private final int nominalLightLevel;

    LampBulbSpec(
            String id,
            LampTechnology technology,
            double nominalVoltage,
            double nominalPower,
            int nominalLightLevel
    ) {
        this.id = id;
        this.technology = technology;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.resistance = (nominalVoltage * nominalVoltage) / nominalPower;
        this.nominalLightLevel = nominalLightLevel;
    }

    public String getId() {
        return id;
    }

    public LampTechnology getTechnology() {
        return technology;
    }

    public double getNominalVoltage() {
        return nominalVoltage;
    }

    public double getNominalPower() {
        return nominalPower;
    }

    public double getResistance() {
        return resistance;
    }

    public int getNominalLightLevel() {
        return nominalLightLevel;
    }

    /**
     * Computes Minecraft light level (0..15) for the given applied voltage.
     */
    public int computeLightLevel(double appliedVoltage) {
        double absV = Math.abs(appliedVoltage);
        double minV = nominalVoltage * technology.getMinimalUFactor();
        if (!Double.isFinite(absV) || absV < minV || nominalVoltage <= minV) {
            return 0;
        }
        int level = (int) (((absV - minV) / (nominalVoltage - minV)) * nominalLightLevel);
        return Math.max(0, Math.min(15, level));
    }

    /**
     * Advances remaining bulb lifetime in hours using the exact 1.7.10 {@code LampDescriptor.decreaseLampLife} law.
     */
    public double stepLifeHours(double currentLifeHours, double appliedVoltage, double dtSeconds) {
        if (!Double.isFinite(currentLifeHours) || currentLifeHours <= 0.0) {
            return 0.0;
        }
        if (!Double.isFinite(dtSeconds) || dtSeconds <= 0.0) {
            return currentLifeHours;
        }
        double absV = Math.abs(appliedVoltage);
        if (!Double.isFinite(absV)) {
            return currentLifeHours;
        }
        double minV = nominalVoltage * technology.getMinimalUFactor();
        double lifeLostPerSecond;
        if (absV > nominalVoltage) {
            double base = Math.pow(10.0, 4.0 / nominalVoltage);
            lifeLostPerSecond = Math.pow(base, absV - nominalVoltage) / 3600.0;
        } else if (absV >= minV) {
            double slope = 1.0 / (nominalVoltage * (1.0 - technology.getMinimalUFactor()));
            double intercept = 1.0 - slope * nominalVoltage;
            lifeLostPerSecond = Math.max(0.0, (slope * absV + intercept) / 3600.0);
        } else {
            lifeLostPerSecond = 0.0;
        }
        return Math.max(0.0, currentLifeHours - lifeLostPerSecond * dtSeconds);
    }
}
