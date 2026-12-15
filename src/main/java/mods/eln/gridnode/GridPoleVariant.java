package mods.eln.gridnode;

/**
 * All 4 high-voltage grid pole/tower variants ported from ElectricalAge 1.7.10
 * ({@code gridnode/electricalpole}).
 */
public enum GridPoleVariant {
    UTILITY_POLE(
            "utility_pole",
            Kind.OVERHEAD,
            40,
            51200.0,
            4,
            new double[]{0.251, 3.971, -0.200},
            new double[]{0.251, 3.971, 1.200}
    ),
    UTILITY_POLE_TRANSFORMER(
            "utility_pole_transformer",
            Kind.TRANSFORMER_TO_GROUND,
            40,
            51200.0,
            4,
            new double[]{0.251, 3.971, -0.200},
            new double[]{0.251, 3.971, 1.200}
    ),
    DIRECT_UTILITY_POLE(
            "direct_utility_pole",
            Kind.SHUNT_TO_GROUND,
            40,
            51200.0,
            4,
            new double[]{0.251, 3.971, -0.200},
            new double[]{0.251, 3.971, 1.200}
    ),
    TRANSMISSION_TOWER(
            "transmission_tower",
            Kind.OVERHEAD,
            96,
            51200.0,
            9,
            new double[]{0.499, 7.373, 4.340},
            new double[]{0.499, 7.377, -3.339}
    );

    public enum Kind {
        OVERHEAD,
        TRANSFORMER_TO_GROUND,
        SHUNT_TO_GROUND
    }

    private final String registryName;
    private final Kind kind;
    private final int connectRange;
    private final double voltageLimitV;
    private final int structureHeight;
    private final double[] anchorP;
    private final double[] anchorG;

    GridPoleVariant(
            String registryName,
            Kind kind,
            int connectRange,
            double voltageLimitV,
            int structureHeight,
            double[] anchorP,
            double[] anchorG
    ) {
        this.registryName = registryName;
        this.kind = kind;
        this.connectRange = connectRange;
        this.voltageLimitV = voltageLimitV;
        this.structureHeight = structureHeight;
        this.anchorP = anchorP;
        this.anchorG = anchorG;
    }

    public String registryName() {
        return registryName;
    }

    public Kind kind() {
        return kind;
    }

    public int connectRange() {
        return connectRange;
    }

    public double voltageLimitV() {
        return voltageLimitV;
    }

    public int structureHeight() {
        return structureHeight;
    }

    public boolean includesTransformer() {
        return kind == Kind.TRANSFORMER_TO_GROUND;
    }

    public boolean exposesGroundPort() {
        return kind != Kind.OVERHEAD;
    }

    public double[] anchorP() {
        return anchorP.clone();
    }

    public double[] anchorG() {
        return anchorG.clone();
    }
}
