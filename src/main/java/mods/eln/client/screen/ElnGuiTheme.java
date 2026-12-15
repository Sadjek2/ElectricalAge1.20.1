package mods.eln.client.screen;

/**
 * Material palettes and hardware motifs for ElectricalAge instrument GUIs.
 * Each theme models a distinct physical enclosure (cast-iron firebox, oil-rubbed generator chassis,
 * substation switchgear cabinet, laboratory oscilloscope, DIN-rail SCADA module, etc.).
 */
public enum ElnGuiTheme {
    FURNACE_IRON(
            0xFF2E2927, // bodyBg
            0xFF473F3B, // bevelLight
            0xFF1A1615, // bevelDark
            0xFF0E0C0B, // outerBorder
            0xFF3D3430, // headerBg
            0xFFD45B1E, // accent
            0xFF1A1513, // displayBg
            0xFF4F433D, // displayBorder
            0xFF1F1B19, // slotBg
            0xFF110E0D, // slotDark
            0xFF4D443F, // slotLight
            0xFFFFE4CC, // titleColor
            0xFFD6C5BA, // labelColor
            0xFFA38F82, // mutedColor
            0xFFF29F58, // readoutColor
            HeaderMotif.VENT_LOUVERS
    ),
    GENERATOR_BRASS(
            0xFF2B312C,
            0xFF444D45,
            0xFF191D1A,
            0xFF0D100E,
            0xFF384039,
            0xFFC89B3C,
            0xFF171C18,
            0xFF544B32,
            0xFF1E241F,
            0xFF101411,
            0xFF4C554D,
            0xFFF6E7C1,
            0xFFCBD6CC,
            0xFF93A395,
            0xFFE8C85A,
            HeaderMotif.RIVET_BAR
    ),
    MACHINE_STEEL(
            0xFF31363D,
            0xFF4C545E,
            0xFF1B1E23,
            0xFF0F1114,
            0xFF3D444E,
            0xFF6495B8,
            0xFF161A1F,
            0xFF43505E,
            0xFF22262C,
            0xFF121519,
            0xFF525A66,
            0xFFE6EDF5,
            0xFFC4CED9,
            0xFF8C98A6,
            0xFF7FC4F2,
            HeaderMotif.RIVET_BAR
    ),
    HV_SWITCHGEAR(
            0xFF282D36,
            0xFF424957,
            0xFF161920,
            0xFF0B0D11,
            0xFF343A46,
            0xFFD69E2E,
            0xFF14181F,
            0xFF594A34,
            0xFF1D2129,
            0xFF0E1015,
            0xFF474F5E,
            0xFFF5E6C4,
            0xFFC8D0DC,
            0xFF8C96A6,
            0xFFF0B44C,
            HeaderMotif.HAZARD_STRIPE
    ),
    BATTERY_CHEMICAL(
            0xFF222E33,
            0xFF384B52,
            0xFF131A1D,
            0xFF0A0E10,
            0xFF2B3B42,
            0xFF3DA86E,
            0xFF111A1D,
            0xFF2D4D42,
            0xFF192327,
            0xFF0D1316,
            0xFF3E5259,
            0xFFDCF5E6,
            0xFFBBD0D6,
            0xFF809CA6,
            0xFF5CE094,
            HeaderMotif.CELL_RIBS
    ),
    SOLAR_PHOTOVOLTAIC(
            0xFF1E2D3F,
            0xFF344C69,
            0xFF111A26,
            0xFF090E15,
            0xFF263B54,
            0xFF4CA6E8,
            0xFF101A26,
            0xFF315275,
            0xFF162231,
            0xFF0B121B,
            0xFF395373,
            0xFFE2F1FF,
            0xFFBED4E8,
            0xFF82A1BD,
            0xFF6EC5FF,
            HeaderMotif.SOLAR_GRID
    ),
    LIGHTING_WARM(
            0xFF322C26,
            0xFF4D443B,
            0xFF1C1815,
            0xFF100D0B,
            0xFF40372F,
            0xFFE0A33A,
            0xFF1B1713,
            0xFF5C4B33,
            0xFF241F1A,
            0xFF13100D,
            0xFF574C41,
            0xFFFFF0D1,
            0xFFD9CFC3,
            0xFFA6998A,
            0xFFF5C76B,
            HeaderMotif.WARM_TRIM
    ),
    INSTRUMENT_LAB(
            0xFF212A2E,
            0xFF37454B,
            0xFF12181B,
            0xFF0A0D0F,
            0xFF2A363C,
            0xFF44C488,
            0xFF0E1A17,
            0xFF2A4D40,
            0xFF182024,
            0xFF0C1113,
            0xFF3D4D54,
            0xFFD8F5E7,
            0xFFB6C9CF,
            0xFF7D959E,
            0xFF5FE39B,
            HeaderMotif.CRT_BEZEL
    ),
    SCADA_TELEMETRY(
            0xFF1D2229,
            0xFF333B47,
            0xFF101318,
            0xFF080A0D,
            0xFF252C36,
            0xFF2FA3C7,
            0xFF0D1319,
            0xFF254B5C,
            0xFF151920,
            0xFF0A0C10,
            0xFF384250,
            0xFFDCF4FC,
            0xFFB8C5D4,
            0xFF7D8E9E,
            0xFF5AD1F5,
            HeaderMotif.DIN_RAIL
    );

    public enum HeaderMotif {
        VENT_LOUVERS,
        RIVET_BAR,
        HAZARD_STRIPE,
        CELL_RIBS,
        SOLAR_GRID,
        WARM_TRIM,
        CRT_BEZEL,
        DIN_RAIL
    }

    public final int bodyBg;
    public final int bevelLight;
    public final int bevelDark;
    public final int outerBorder;
    public final int headerBg;
    public final int accent;
    public final int displayBg;
    public final int displayBorder;
    public final int slotBg;
    public final int slotDark;
    public final int slotLight;
    public final int titleColor;
    public final int labelColor;
    public final int mutedColor;
    public final int readoutColor;
    public final HeaderMotif motif;

    ElnGuiTheme(
            int bodyBg,
            int bevelLight,
            int bevelDark,
            int outerBorder,
            int headerBg,
            int accent,
            int displayBg,
            int displayBorder,
            int slotBg,
            int slotDark,
            int slotLight,
            int titleColor,
            int labelColor,
            int mutedColor,
            int readoutColor,
            HeaderMotif motif
    ) {
        this.bodyBg = bodyBg;
        this.bevelLight = bevelLight;
        this.bevelDark = bevelDark;
        this.outerBorder = outerBorder;
        this.headerBg = headerBg;
        this.accent = accent;
        this.displayBg = displayBg;
        this.displayBorder = displayBorder;
        this.slotBg = slotBg;
        this.slotDark = slotDark;
        this.slotLight = slotLight;
        this.titleColor = titleColor;
        this.labelColor = labelColor;
        this.mutedColor = mutedColor;
        this.readoutColor = readoutColor;
        this.motif = motif;
    }
}
