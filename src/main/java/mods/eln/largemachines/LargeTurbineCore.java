package mods.eln.largemachines;

import mods.eln.fluid.FuelRegistry;
import mods.eln.fluid.PreciseFluidTank;
import mods.eln.mechanical.ShaftNetwork;

import java.util.Set;

/**
 * Pure Java 17 core for fuel/steam-driven rotational prime movers:
 * <ul>
 *   <li>{@link Kind#LARGE_STEAM_TURBINE}</li>
 *   <li>{@link Kind#LARGE_GAS_TURBINE}</li>
 *   <li>{@link Kind#RADIAL_MOTOR}</li>
 * </ul>
 */
public class LargeTurbineCore {
    public enum Kind {
        LARGE_STEAM_TURBINE("large_steam_turbine", FuelRegistry.FuelCategory.STEAM, 200.0, 10.0, 0.45, 4000),
        LARGE_GAS_TURBINE("large_gas_turbine", FuelRegistry.FuelCategory.GASOLINE, 64.0, 6.0, 0.42, 4000),
        RADIAL_MOTOR("radial_motor", FuelRegistry.FuelCategory.GASOLINE, 64.0, 3.0, 0.35, 2000);

        private final String id;
        private final FuelRegistry.FuelCategory fuelCategory;
        private final double maxConsumptionMbPerSec;
        private final double shaftMass;
        private final double efficiency;
        private final int tankCapacityMb;

        Kind(String id, FuelRegistry.FuelCategory fuelCategory, double maxConsumptionMbPerSec,
             double shaftMass, double efficiency, int tankCapacityMb) {
            this.id = id;
            this.fuelCategory = fuelCategory;
            this.maxConsumptionMbPerSec = maxConsumptionMbPerSec;
            this.shaftMass = shaftMass;
            this.efficiency = efficiency;
            this.tankCapacityMb = tankCapacityMb;
        }

        public String id() { return id; }
        public FuelRegistry.FuelCategory fuelCategory() { return fuelCategory; }
        public double maxConsumptionMbPerSec() { return maxConsumptionMbPerSec; }
        public double shaftMass() { return shaftMass; }
        public double efficiency() { return efficiency; }
        public int tankCapacityMb() { return tankCapacityMb; }
    }

    private final Kind kind;
    private final PreciseFluidTank tank;
    private double throttle = 1.0;
    private double lastMechanicalPowerW = 0.0;

    public LargeTurbineCore(Kind kind) {
        this.kind = kind;
        Set<String> allowed = kind.fuelCategory() == FuelRegistry.FuelCategory.STEAM
                ? Set.of("spentsteam", "steam", "hotsteam", "superhotsteam", "ultrahotsteam")
                : Set.of("methanol", "biofuel", "bioethanol", "ethanol", "lpg", "naphtha",
                         "fuel", "gasoline", "kerosene", "rocket_fuel", "gas", "naturalgas");
        this.tank = new PreciseFluidTank(kind.tankCapacityMb(), allowed);
    }

    public Kind getKind() {
        return kind;
    }

    public PreciseFluidTank getTank() {
        return tank;
    }

    public double getThrottle() {
        return throttle;
    }

    public void setThrottle(double throttle) {
        if (Double.isFinite(throttle)) {
            this.throttle = Math.max(0.0, Math.min(1.0, throttle));
        }
    }

    public double getLastMechanicalPowerW() {
        return lastMechanicalPowerW;
    }

    /**
     * Consumes fuel/steam for {@code dtSeconds} and injects mechanical energy into {@code shaft}.
     */
    public void step(double dtSeconds, ShaftNetwork shaft) {
        if (dtSeconds <= 0.0 || !Double.isFinite(dtSeconds) || throttle <= 0.0 || tank.getAmountMb() <= 0) {
            lastMechanicalPowerW = 0.0;
            return;
        }
        String fluidName = tank.getFluidId();
        double energyPerMb = FuelRegistry.heatEnergyPerMilliBucket(fluidName);
        if (energyPerMb <= 0.0) {
            lastMechanicalPowerW = 0.0;
            return;
        }
        double requestedMb = kind.maxConsumptionMbPerSec() * throttle * dtSeconds;
        double drainedMb = tank.drainPrecise(requestedMb);
        double mechEnergyJ = drainedMb * energyPerMb * kind.efficiency();
        lastMechanicalPowerW = mechEnergyJ / dtSeconds;
        if (shaft != null && mechEnergyJ > 0.0) {
            shaft.setEnergy(shaft.getEnergy() + mechEnergyJ);
        }
    }
}
