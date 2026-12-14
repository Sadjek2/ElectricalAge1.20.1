package mods.eln.machines;

/**
 * Voltage/power tier for standard ElectricalAge processing machines (1.7.10 parity).
 * <ul>
 *   <li>{@link #LV_50V}: 50 V nominal, 200 W nominal ({@code R = 12.5 Ω})</li>
 *   <li>{@link #MV_200V}: 200 V nominal, 2000 W nominal ({@code R = 20.0 Ω})</li>
 * </ul>
 */
public enum ElectricalMachineTier {
    LV_50V("50v", 50.0, 200.0),
    MV_200V("200v", 200.0, 2000.0);

    private final String suffix;
    private final double nominalVoltage;
    private final double nominalPower;
    private final double nominalResistanceOhm;

    ElectricalMachineTier(String suffix, double nominalVoltage, double nominalPower) {
        this.suffix = suffix;
        this.nominalVoltage = nominalVoltage;
        this.nominalPower = nominalPower;
        this.nominalResistanceOhm = (nominalVoltage * nominalVoltage) / nominalPower;
    }

    public String suffix() {
        return suffix;
    }

    public double nominalVoltage() {
        return nominalVoltage;
    }

    public double nominalPower() {
        return nominalPower;
    }

    public double nominalResistanceOhm() {
        return nominalResistanceOhm;
    }

    public double maxSafeVoltage() {
        return nominalVoltage * 1.3;
    }
}
