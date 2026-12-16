package mods.eln.railroad;

import mods.eln.sim.mna.misc.MnaConst;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ElectricMinecartCoreTest {

    @Test
    void chargesFromVoltageAndPropels() {
        ElectricMinecartCore cart = new ElectricMinecartCore();
        assertEquals(0.0, cart.getEnergyBufferJ(), 1e-9);
        assertEquals(0.0, cart.consumePropulsionEnergy(), 1e-9);

        double absorbed = cart.chargeFromVoltage(200.0, 1.0);
        assertTrue(absorbed > 0.0);
        assertEquals(absorbed, cart.getEnergyBufferJ(), 1e-9);

        double factor = cart.consumePropulsionEnergy();
        assertEquals(1.0, factor, 1e-9);
        assertEquals(absorbed - ElectricMinecartCore.MAX_PROPULSION_ENERGY_PER_TICK_J, cart.getEnergyBufferJ(), 1e-9);
    }

    @Test
    void fullBufferReportsHighImpedanceAndCapsEnergy() {
        ElectricMinecartCore cart = new ElectricMinecartCore();
        cart.setEnergyBufferJ(ElectricMinecartCore.ENERGY_BUFFER_TARGET_J * 2.0);
        assertEquals(ElectricMinecartCore.ENERGY_BUFFER_TARGET_J, cart.getEnergyBufferJ(), 1e-9);
        assertEquals(MnaConst.highImpedance, cart.computeChargeResistanceOhm(), 1e-6);
        assertEquals(0.0, cart.chargeFromVoltage(200.0, 1.0), 1e-9);
    }
}
