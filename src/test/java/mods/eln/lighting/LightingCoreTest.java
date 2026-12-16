package mods.eln.lighting;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LightingCoreTest {
    private static final double EPS = 1e-6;

    @Test
    void bulbSpecsComputeLightLevelAndOvervoltageAging() {
        assertEquals(0, LampBulbSpec.INCANDESCENT_50V.computeLightLevel(20.0));
        assertEquals(14, LampBulbSpec.INCANDESCENT_50V.computeLightLevel(50.0));
        assertEquals(15, LampBulbSpec.HALOGEN_200V.computeLightLevel(200.0));

        // LED requires >= 0.75 * 50 = 37.5V to light up
        assertEquals(0, LampBulbSpec.LED_50V.computeLightLevel(35.0));
        assertEquals(14, LampBulbSpec.LED_50V.computeLightLevel(50.0));

        // Overvoltage accelerates aging dramatically
        double nominalNext = LampBulbSpec.INCANDESCENT_50V.stepLifeHours(24.0, 50.0, 1.0);
        double overvoltNext = LampBulbSpec.INCANDESCENT_50V.stepLifeHours(24.0, 75.0, 1.0);
        assertTrue(overvoltNext < nominalNext);
    }

    @Test
    void socketVariantsFilterAcceptedTechnologiesAndEmitLightInWiredCircuit() {
        assertTrue(LampSocketVariant.CLASSIC.accepts(LampBulbSpec.INCANDESCENT_50V));
        assertFalse(LampSocketVariant.CLASSIC.accepts(LampBulbSpec.HALOGEN_200V));
        assertTrue(LampSocketVariant.STREET_LIGHT.accepts(LampBulbSpec.HALOGEN_200V));
        assertTrue(LampSocketVariant.FLUORESCENT.accepts(LampBulbSpec.FLUORESCENT_50V));
        assertFalse(LampSocketVariant.FLUORESCENT.accepts(LampBulbSpec.CARBON_50V));

        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource source = new VoltageSource("src", srcLoad, null);
        source.setVoltage(50.0);

        LampSocketCore socket = new LampSocketCore(LampSocketVariant.CLASSIC, () -> 1.0);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(source);
        socket.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, socket.getElectricalLoad()));

        // Step once to apply lamp resistance, then solve steady state
        socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 0.0, 0.05, 0.0);
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        LampSocketCore.TickResult res = socket.step(LampBulbSpec.INCANDESCENT_50V, 24.0, 0.0, 0.05, 0.0);
        assertTrue(res.lightLevel() >= 13);
        assertFalse(res.burnedOut());
    }

    @Test
    void lampSupplyAggregatesConductanceAndPowersWirelessSockets() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource source = new VoltageSource("src", srcLoad, null);
        source.setVoltage(50.0);

        LampSupplyCore supply = new LampSupplyCore(() -> 1.0);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(source);
        supply.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, supply.getElectricalLoad()));

        LampSocketCore socket1 = new LampSocketCore(LampSocketVariant.SIMPLE, () -> 1.0);
        LampSocketCore socket2 = new LampSocketCore(LampSocketVariant.FLAT, () -> 1.0);
        socket1.setPoweredByLampSupply(true);
        socket2.setPoweredByLampSupply(true);

        assertTrue(supply.isChannelActive("Default channel"));
        supply.addLoadResistance(LampBulbSpec.INCANDESCENT_50V.getResistance());
        supply.addLoadResistance(LampBulbSpec.LED_50V.getResistance());
        supply.stepSupply(0.05);

        double expectedG = (1.0 / LampBulbSpec.INCANDESCENT_50V.getResistance())
                + (1.0 / LampBulbSpec.LED_50V.getResistance());
        assertEquals(expectedG, supply.getLastTotalConductance(), EPS);

        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        assertTrue(supply.getVoltage() > 49.0);
        LampSocketCore.TickResult res1 = socket1.step(LampBulbSpec.INCANDESCENT_50V, 24.0, supply.getVoltage(), 0.05, 0.0);
        LampSocketCore.TickResult res2 = socket2.step(LampBulbSpec.LED_50V, 672.0, supply.getVoltage(), 0.05, 0.0);
        assertTrue(res1.lightLevel() >= 13);
        assertTrue(res2.lightLevel() >= 13);
    }

    @Test
    void lampSocketRequiresCableToEmitLight() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.01);
        VoltageSource source = new VoltageSource("src", srcLoad, null);
        source.setVoltage(50.0);

        LampSocketCore socket = new LampSocketCore(LampSocketVariant.CLASSIC, () -> 1.0);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(source);
        socket.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, socket.getElectricalLoad()));

        // Without cable installed, lamp stays off and preserves bulb life
        LampSocketCore.TickResult noCable = socket.step(LampBulbSpec.INCANDESCENT_50V, false, 24.0, 0.0, 0.05, 0.0);
        sim.step();
        assertEquals(0, noCable.lightLevel());
        assertEquals(24.0, noCable.nextLifeHours(), EPS);
        assertFalse(noCable.burnedOut());

        // With cable installed, lamp conducts and lights up
        socket.step(LampBulbSpec.INCANDESCENT_50V, true, 24.0, 0.0, 0.05, 0.0);
        for (int i = 0; i < 5; i++) {
            sim.step();
        }
        LampSocketCore.TickResult withCable = socket.step(LampBulbSpec.INCANDESCENT_50V, true, 24.0, 0.0, 0.05, 0.0);
        assertTrue(withCable.lightLevel() >= 13);
        assertTrue(withCable.nextLifeHours() < 24.0);
        assertFalse(withCable.burnedOut());
    }
}
