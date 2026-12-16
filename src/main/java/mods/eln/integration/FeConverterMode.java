package mods.eln.integration;

/**
 * Operating mode for {@link FeConverterCore}:
 * <ul>
 *   <li>{@link #ELN_TO_FE}: absorbs ElectricalAge power and stores it as Forge Energy (FE).</li>
 *   <li>{@link #FE_TO_ELN}: draws Forge Energy (FE) from the internal buffer to drive a 200 V ELN bus.</li>
 * </ul>
 */
public enum FeConverterMode {
    ELN_TO_FE(0, "eln_to_fe"),
    FE_TO_ELN(1, "fe_to_eln");

    private final int id;
    private final String translationSuffix;

    FeConverterMode(int id, String translationSuffix) {
        this.id = id;
        this.translationSuffix = translationSuffix;
    }

    public int getId() {
        return id;
    }

    public String getTranslationSuffix() {
        return translationSuffix;
    }

    public FeConverterMode toggled() {
        return this == ELN_TO_FE ? FE_TO_ELN : ELN_TO_FE;
    }

    public static FeConverterMode fromId(int id) {
        return id == FE_TO_ELN.id ? FE_TO_ELN : ELN_TO_FE;
    }
}
