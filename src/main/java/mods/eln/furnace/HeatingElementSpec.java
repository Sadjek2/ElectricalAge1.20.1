package mods.eln.furnace;

/**
 * Pure-Java specification of ElectricalAge Heating Elements ({@code HeatingCorpElement} in 1.7.10).
 * <p>
 * Defines nominal voltage {@code U_nom}, nominal power {@code P_nom}, maximal power {@code P_max},
 * and derived resistance {@code R = U_nom^2 / P_nom}.
 */
public enum HeatingElementSpec {
    COPPER_50V_SMALL("heating_element_50v_copper_small", 50.0, 150.0, 190.0),
    COPPER_50V("heating_element_50v_copper", 50.0, 250.0, 320.0),
    COPPER_200V_SMALL("heating_element_200v_copper_small", 200.0, 400.0, 500.0),
    COPPER_200V("heating_element_200v_copper", 200.0, 600.0, 750.0),

    IRON_50V_SMALL("heating_element_50v_iron_small", 50.0, 180.0, 225.0),
    IRON_50V("heating_element_50v_iron", 50.0, 375.0, 480.0),
    IRON_200V_SMALL("heating_element_200v_iron_small", 200.0, 600.0, 750.0),
    IRON_200V("heating_element_200v_iron", 200.0, 900.0, 1050.0),

    TUNGSTEN_50V_SMALL("heating_element_50v_tungsten_small", 50.0, 240.0, 300.0),
    TUNGSTEN_50V("heating_element_50v_tungsten", 50.0, 500.0, 640.0),
    TUNGSTEN_200V_SMALL("heating_element_200v_tungsten_small", 200.0, 800.0, 1000.0),
    TUNGSTEN_200V("heating_element_200v_tungsten", 200.0, 1200.0, 1500.0),

    TUNGSTEN_800V_SMALL("heating_element_800v_tungsten_small", 800.0, 3600.0, 4800.0),
    TUNGSTEN_800V("heating_element_800v_tungsten", 800.0, 4812.0, 6015.0),
    TUNGSTEN_3200V_SMALL("heating_element_3200v_tungsten_small", 3200.0, 4000.0, 6000.0),
    TUNGSTEN_3200V("heating_element_3200v_tungsten", 3200.0, 12000.0, 15000.0);

    public final String idSuffix;
    public final double nominalVoltage;
    public final double nominalPower;
    public final double maximalPower;
    public final double resistance;
    public final double maxVoltageFromPower;

    HeatingElementSpec(String idSuffix, double nominalVoltage, double nominalPower, double maximalPower) {
        this.idSuffix = idSuffix;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.maximalPower = maximalPower;
        this.resistance = (nominalVoltage * nominalVoltage) / nominalPower;
        this.maxVoltageFromPower = Math.sqrt(maximalPower * this.resistance);
    }
}
