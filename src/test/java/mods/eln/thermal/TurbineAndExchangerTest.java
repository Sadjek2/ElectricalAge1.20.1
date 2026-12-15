package mods.eln.thermal;

import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link HeatTurbineCore} (50V &amp; 200V) and {@link ThermalHeatExchangerCore}
 * on production {@link Simulator} ({@code overSampling = 50}).
 */
class TurbineAndExchangerTest {

    private static Simulator newProductionSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    @Test
    void fullThermalPowerPlantChainGeneratesElectricityAndExchangerCoolsColdSide() {
        Simulator sim = newProductionSimulator();
        HeatFurnaceCore furnace = new HeatFurnaceCore(() -> 1.0);
        ThermalCableCore hotCable = new ThermalCableCore(() -> 1.0);
        HeatTurbineCore turbine = new HeatTurbineCore(HeatTurbineTier.LV_50V, () -> 1.0);
        ThermalCableCore coldCable = new ThermalCableCore(() -> 1.0);
        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore();

        furnace.attachToSimulator(sim);
        hotCable.attachToSimulator(sim);
        turbine.attachToSimulator(sim);
        coldCable.attachToSimulator(sim);
        exchanger.attachToSimulator(sim);

        sim.addThermalConnection(new ThermalConnection(furnace.getThermalLoad(), hotCable.getThermalLoad()));
        sim.addThermalConnection(new ThermalConnection(hotCable.getThermalLoad(), turbine.getWarmLoad()));
        sim.addThermalConnection(new ThermalConnection(turbine.getCoolLoad(), coldCable.getThermalLoad()));
        sim.addThermalConnection(new ThermalConnection(coldCable.getThermalLoad(), exchanger.getThermalLoad()));

        // Connect a 5 Ohm load resistor to the 50V turbine (~500 W at 50V)
        Resistor load = new Resistor(turbine.getInputLoad(), null).setResistance(5.0);
        sim.addElectricalComponent(load);

        furnace.setTakeFuel(true);
        furnace.setGain(1.0);

        for (int tick = 0; tick < 600; tick++) {
            if (furnace.canAcceptFuel()) {
                furnace.feedFuelEnergyJ(HeatFurnaceCore.COAL_ENERGY_REFERENCE_J);
            }
            if (exchanger.getInputMb() < 500) {
                exchanger.fillInput(ThermalHeatExchangerCore.FLUID_WATER, 500, false);
            }
            sim.step();
        }

        assertTrue(turbine.getDeltaTC() > 100.0, "Turbine must maintain strong ΔT with furnace + water exchanger");
        assertTrue(turbine.getOutputVoltageV() > 25.0, "50V turbine must generate voltage under load");
        assertTrue(turbine.getLastElectricalPowerW() > 100.0, "50V turbine must deliver electrical power");
        assertTrue(turbine.getLastThermalTransferW() > turbine.getLastElectricalPowerW(),
                "Carnot physics: thermal power drawn must exceed electrical power output");
        assertFalse(turbine.isDestroyed(), "Turbine should operate safely within limits");
    }

    @Test
    void turbine200VMatchesNominalVoltageAndCapsOverloadPower() {
        Simulator sim = newProductionSimulator();
        HeatTurbineCore turbine = new HeatTurbineCore(HeatTurbineTier.MV_200V, () -> 1.0);
        turbine.attachToSimulator(sim);

        // Open-circuit check at nominal ΔT = 350 C (1.7.10 TtoU[5] = 1.15 * nominalU = 230 V open-circuit)
        turbine.setWarmTempRelC(350.0);
        turbine.setCoolTempRelC(0.0);
        sim.step();
        assertEquals(230.0, turbine.getOutputVoltageV(), 5.0, "200V turbine open-circuit voltage at ΔT=350 C");

        // Heavy overload resistor (2 Ohm -> would be 20 kW at 200V without power cap)
        Resistor shortLoad = new Resistor(turbine.getInputLoad(), null).setResistance(2.0);
        sim.addElectricalComponent(shortLoad);
        turbine.setWarmTempRelC(350.0);
        turbine.setCoolTempRelC(0.0);
        sim.step();

        double maxAllowedPower = HeatTurbineTier.MV_200V.nominalPowerW() * HeatTurbineCore.MAX_POWER_OVERLOAD_FACTOR;
        assertTrue(turbine.getLastElectricalPowerW() <= maxAllowedPower + 25.0,
                "Turbine power must be capped near 1.5 * nominalP (3000 W), got " + turbine.getLastElectricalPowerW());
    }

    @Test
    void exchangerWaterCoolsLavaHeatsAndSupportsFluidConversion() {
        Simulator sim = newProductionSimulator();
        ThermalHeatExchangerCore waterExchanger = new ThermalHeatExchangerCore();
        waterExchanger.attachToSimulator(sim);

        // Below 80 C rel: water should NOT boil
        waterExchanger.setTemperatureRelC(50.0);
        assertEquals(1000, waterExchanger.fillInput(ThermalHeatExchangerCore.FLUID_WATER, 1000, false));
        sim.step();
        assertEquals(1000, waterExchanger.getInputMb(), "Water must not boil below 80 C rel");

        // Above 80 C rel: water boils and cools thermalLoad
        waterExchanger.setTemperatureRelC(250.0);
        for (int i = 0; i < 20; i++) {
            sim.step();
        }
        assertTrue(waterExchanger.getInputMb() < 1000, "Water should be consumed above 80 C rel");
        assertTrue(waterExchanger.getTemperatureRelC() < 150.0, "Boiling water must cool the exchanger");

        // Lava heating below 600 C rel
        ThermalHeatExchangerCore lavaExchanger = new ThermalHeatExchangerCore();
        lavaExchanger.attachToSimulator(sim);
        lavaExchanger.setTemperatureRelC(0.0);
        assertEquals(500, lavaExchanger.fillInput(ThermalHeatExchangerCore.FLUID_LAVA, 500, false));
        for (int i = 0; i < 20; i++) {
            sim.step();
        }
        assertTrue(lavaExchanger.getInputMb() < 500, "Lava should be consumed below 600 C rel");
        assertTrue(lavaExchanger.getTemperatureRelC() > 100.0, "Lava must heat the exchanger");

        // Custom fluid-to-fluid pair (water -> steam 10:1) + external 0-5V control
        var steamPair = new ThermalHeatExchangerCore.ThermalFluidPair(
                "minecraft:water", "eln:steam", -200.0, 10, 10.0, 80.0, null
        );
        ThermalHeatExchangerCore boiler = new ThermalHeatExchangerCore(List.of(steamPair), () -> 1.0);
        boiler.attachToSimulator(sim);
        boiler.setControlExternal(true);
        VoltageSource cmd = new VoltageSource("exchanger_cmd", boiler.getElectricalControlLoad(), null);
        sim.addElectricalComponent(cmd);

        boiler.setTemperatureRelC(300.0);
        boiler.fillInput("minecraft:water", 100, false);

        // 0 V external signal -> 0 flow
        cmd.setVoltage(0.0);
        sim.step();
        assertEquals(0, boiler.getOutputMb());

        // 2.5 V external signal -> 50% rate -> 5 mB water -> 50 mB steam
        cmd.setVoltage(2.5);
        sim.step();
        assertEquals("eln:steam", boiler.getOutputFluidId());
        assertEquals(50, boiler.getOutputMb());
        assertEquals(50, boiler.drainOutput(100, false));
        assertEquals(0, boiler.getOutputMb());
    }

    @Test
    void turbineAndExchangerWatchdogsAndDetachWorkCleanly() {
        Simulator sim = newProductionSimulator();
        HeatTurbineCore turbine = new HeatTurbineCore(HeatTurbineTier.LV_50V, () -> 1.0);
        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore(ThermalHeatExchangerCore.defaultPairs(), () -> 1.0);

        AtomicBoolean turbineBoom = new AtomicBoolean(false);
        AtomicBoolean exchangerBoom = new AtomicBoolean(false);
        turbine.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                turbineBoom.set(true);
            }

            @Override
            public String describe() {
                return "test-turbine";
            }
        });
        exchanger.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                exchangerBoom.set(true);
            }

            @Override
            public String describe() {
                return "test-exchanger";
            }
        });

        turbine.attachToSimulator(sim);
        exchanger.attachToSimulator(sim);

        for (int i = 0; i < 600 && (!turbineBoom.get() || !exchangerBoom.get()); i++) {
            turbine.setWarmTempRelC(HeatTurbineTier.LV_50V.warmLimitRelC() + 200.0);
            exchanger.setTemperatureRelC(ThermalHeatExchangerCore.WARM_LIMIT_REL_C + 200.0);
            sim.step();
        }

        assertTrue(turbineBoom.get(), "Turbine thermal watchdog must fire above 2*nominalDeltaT");
        assertTrue(exchangerBoom.get(), "Exchanger thermal watchdog must fire above 780 C rel");

        turbine.detachFromSimulator(sim);
        exchanger.detachFromSimulator(sim);
        assertFalse(sim.isRegistered(turbine.getInputLoad()));
        assertFalse(sim.isRegistered(exchanger.getElectricalControlLoad()));
        assertDoesNotThrow(sim::step);
    }

    @Test
    void defaultPairsConvertColdWaterToHotWaterAndBack() {
        Simulator sim = newProductionSimulator();
        ThermalHeatExchangerCore exchanger = new ThermalHeatExchangerCore();
        exchanger.attachToSimulator(sim);

        assertEquals(200, exchanger.fillInput(ThermalHeatExchangerCore.FLUID_COLD_WATER, 200, false));
        for (int i = 0; i < 12; i++) {
            exchanger.setTemperatureRelC(120.0);
            sim.step();
        }
        assertEquals(0, exchanger.getInputMb());
        assertEquals(ThermalHeatExchangerCore.FLUID_HOT_WATER, exchanger.getOutputFluidId());
        assertEquals(200, exchanger.getOutputMb());
        assertEquals(200, exchanger.drainOutput(200, false));

        assertEquals(100, exchanger.fillInput(ThermalHeatExchangerCore.FLUID_HOT_WATER, 100, false));
        for (int i = 0; i < 6; i++) {
            exchanger.setTemperatureRelC(0.0);
            sim.step();
        }
        assertEquals(0, exchanger.getInputMb());
        assertEquals(ThermalHeatExchangerCore.FLUID_COLD_WATER, exchanger.getOutputFluidId());
        assertEquals(100, exchanger.getOutputMb());

        exchanger.detachFromSimulator(sim);
    }
}
