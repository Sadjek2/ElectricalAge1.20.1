package mods.eln.sim;

/**
 * Thermal node state in {@link Simulator} (temperature relative to ambient in 1.7.10 convention,
 * heat capacity {@code C}, ambient resistance {@code Rp}, and conductive resistance {@code Rs}).
 * <p>
 * Ported from {@code mods.eln.sim.ThermalLoad} in ElectricalAge 1.7.10.
 */
public class ThermalLoad {
    public static final ThermalLoad externalLoad = new ThermalLoad(0.0, 0.0, 0.0, 0.0);

    public double temperatureCelsius;
    public double Rp;
    public double Rs;
    public double heatCapacity;

    public double Pc;
    public double Prs;
    public double Psp;

    public double PrsTemp = 0.0;
    public double PspTemp = 0.0;
    public double PcTemp = 0.0;

    private boolean isSlow;

    public ThermalLoad() {
        setHighImpedance();
        this.temperatureCelsius = 0.0;
    }

    public ThermalLoad(double Tc, double Rp, double Rs, double heatCapacity) {
        this.temperatureCelsius = Tc;
        this.Rp = Rp;
        this.Rs = Rs;
        this.heatCapacity = heatCapacity;
    }

    public void setRsByTao(double tao) {
        Rs = tao / heatCapacity;
    }

    public void setHighImpedance() {
        Rs = 1e9;
        heatCapacity = 1.0;
        Rp = 1e9;
    }

    public void setRp(double Rp) {
        this.Rp = Rp;
    }

    public double getPower() {
        if (Double.isNaN(Prs) || Double.isNaN(Pc) || Double.isNaN(temperatureCelsius)
                || Double.isNaN(Rp) || Double.isNaN(Psp)) {
            return 0.0;
        }
        return (Prs + Math.abs(Pc) + temperatureCelsius / Rp + Psp) / 2.0;
    }

    public void set(double Rs, double Rp, double C) {
        this.Rp = Rp;
        this.Rs = Rs;
        this.heatCapacity = C;
    }

    public static void moveEnergy(double energy, double time, ThermalLoad from, ThermalLoad to) {
        if (Double.isNaN(energy) || Double.isNaN(time) || time == 0.0
                || Double.isNaN(from.PcTemp) || Double.isNaN(from.PspTemp)) {
            return;
        }
        double power = energy / time;
        double absP = Math.abs(power);
        from.PcTemp -= power;
        to.PcTemp += power;
        from.PspTemp += absP;
        to.PspTemp += absP;
    }

    public static void movePower(double power, ThermalLoad from, ThermalLoad to) {
        if (Double.isNaN(power) || Double.isNaN(from.PcTemp) || Double.isNaN(from.PspTemp)) {
            return;
        }
        double absP = Math.abs(power);
        from.PcTemp -= power;
        to.PcTemp += power;
        from.PspTemp += absP;
        to.PspTemp += absP;
    }

    public void movePowerTo(double power) {
        if (Double.isNaN(power)) {
            return;
        }
        PcTemp += power;
        PspTemp += power;
    }

    public double getTemperature() {
        if (Double.isNaN(temperatureCelsius)) {
            temperatureCelsius = 0.0;
        }
        return temperatureCelsius;
    }

    public boolean isSlow() {
        return isSlow;
    }

    public void setAsSlow() {
        isSlow = true;
    }

    public void setAsFast() {
        isSlow = false;
    }
}
