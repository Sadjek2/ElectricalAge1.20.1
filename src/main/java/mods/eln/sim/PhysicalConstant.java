package mods.eln.sim;

/**
 * Physical constants used by ElectricalAge thermal and electrical simulation.
 * <p>
 * Ported from {@code mods.eln.sim.PhysicalConstant} in ElectricalAge 1.7.10.
 */
public final class PhysicalConstant {
    public static final double zeroCelsiusInKelvin = 273.15;
    public static final double ambientTemperatureCelsius = 20.0;
    public static final double ambientTemperatureKelvin = zeroCelsiusInKelvin + ambientTemperatureCelsius;
    public static final double minTemperatureCelsius = -80.0;
    public static final double maxTemperatureCelsius = 1200.0;

    private PhysicalConstant() {
    }
}
