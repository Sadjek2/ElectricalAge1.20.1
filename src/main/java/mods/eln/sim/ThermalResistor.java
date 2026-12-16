package mods.eln.sim;

/**
 * Thermal resistor transferring heat power {@code (T_a - T_b) / R_th} between two {@link ThermalLoad}s.
 * <p>
 * Ported from {@code mods.eln.sim.ThermalResistor} in ElectricalAge 1.7.10.
 */
public class ThermalResistor implements IProcess {
    private final ThermalLoad a;
    private final ThermalLoad b;
    protected double thermalResistance;
    protected double thermalResistanceInverse;

    public ThermalResistor(ThermalLoad a, ThermalLoad b) {
        this.a = a;
        this.b = b;
        highImpedance();
    }

    @Override
    public void process(double time) {
        double power = (a.temperatureCelsius - b.temperatureCelsius) * thermalResistanceInverse;
        a.PcTemp -= power;
        b.PcTemp += power;
    }

    public double getPower() {
        return (a.temperatureCelsius - b.temperatureCelsius) * thermalResistanceInverse;
    }

    public void setThermalResistance(double thermalResistance) {
        this.thermalResistance = thermalResistance;
        this.thermalResistanceInverse = 1.0 / thermalResistance;
    }

    public double getThermalResistance() {
        return thermalResistance;
    }

    public void highImpedance() {
        setThermalResistance(1e9);
    }
}
