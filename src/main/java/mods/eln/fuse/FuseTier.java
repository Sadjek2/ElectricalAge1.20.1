package mods.eln.fuse;

import org.jetbrains.annotations.Nullable;

/**
 * Standard electrical fuse ratings (current limit, nominal voltage, series resistance, and blow time).
 */
public enum FuseTier {
    FUSE_10A_50V("10a_50v", 10.0, 50.0, 0.025, 2.0),
    FUSE_20A_50V("20a_50v", 20.0, 50.0, 0.025, 2.0),
    FUSE_25A_200V("25a_200v", 25.0, 200.0, 0.05, 2.5),
    FUSE_40A_800V("40a_800v", 40.0, 800.0, 0.1, 3.0);

    private final String id;
    private final double maxCurrentA;
    private final double nominalVoltageV;
    private final double seriesResistanceOhm;
    private final double blowTimeSeconds;

    FuseTier(
            String id,
            double maxCurrentA,
            double nominalVoltageV,
            double seriesResistanceOhm,
            double blowTimeSeconds
    ) {
        this.id = id;
        this.maxCurrentA = maxCurrentA;
        this.nominalVoltageV = nominalVoltageV;
        this.seriesResistanceOhm = seriesResistanceOhm;
        this.blowTimeSeconds = blowTimeSeconds;
    }

    public String getId() {
        return id;
    }

    public double getMaxCurrentA() {
        return maxCurrentA;
    }

    public double getNominalVoltageV() {
        return nominalVoltageV;
    }

    public double getSeriesResistanceOhm() {
        return seriesResistanceOhm;
    }

    public double getBlowTimeSeconds() {
        return blowTimeSeconds;
    }

    /**
     * Looks up a {@link FuseTier} by its serialized {@link #getId()}, or returns {@code null} if unknown.
     */
    @Nullable
    public static FuseTier fromId(@Nullable String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (FuseTier tier : values()) {
            if (tier.id.equals(id)) {
                return tier;
            }
        }
        return null;
    }
}
