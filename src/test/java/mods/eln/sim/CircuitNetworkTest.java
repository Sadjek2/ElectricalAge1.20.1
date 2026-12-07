package mods.eln.sim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CircuitNetworkTest {
    private static final double EPS = 1e-3;

    @Test
    void solvesOhmsLawForGeneratorAndLamp() {
        // Node 0: 50V generator (R_int = 0.5 Ohm)
        // Node 1: 25 Ohm lamp, connected via 0.5 Ohm wire
        // Total R = 0.5 + 0.5 + 25.0 = 26.0 Ohm -> I = 50 / 26 = 1.923077 A
        CircuitNetwork net = new CircuitNetwork(2);
        net.addVoltageSource(0, 50.0, 0.5);
        net.addResistor(0, 1, 0.5);
        net.addLoadToGround(1, 25.0);

        CircuitNetwork.NodeResult[] res = net.solve();
        double expectedI = 50.0 / 26.0;
        double expectedVLamp = expectedI * 25.0;
        double expectedVGen = 50.0 - expectedI * 0.5;

        assertEquals(expectedVGen, res[0].voltage(), EPS);
        assertEquals(expectedVLamp, res[1].voltage(), EPS);
        assertEquals(expectedI, res[0].current(), EPS);
        assertEquals(expectedI, res[1].current(), EPS);
        assertEquals(expectedVLamp * expectedI, res[1].power(), 1e-2);
    }

    @Test
    void voltageDropsAlongCableChain() {
        // Gen(0) -> Cable(1) -> Cable(2) -> Lamp(3)
        CircuitNetwork net = new CircuitNetwork(4);
        net.addVoltageSource(0, 50.0, 0.5);
        net.addResistor(0, 1, 1.0);
        net.addResistor(1, 2, 1.0);
        net.addResistor(2, 3, 1.0);
        net.addLoadToGround(3, 20.0);

        CircuitNetwork.NodeResult[] res = net.solve();
        assertTrue(res[0].voltage() > res[1].voltage());
        assertTrue(res[1].voltage() > res[2].voltage());
        assertTrue(res[2].voltage() > res[3].voltage());
        assertEquals(res[1].current(), res[2].current(), EPS);
        assertEquals(res[2].current(), res[3].current(), EPS);
    }

    @Test
    void handlesDisconnectedNodesWithoutNaN() {
        CircuitNetwork net = new CircuitNetwork(2);
        net.addVoltageSource(0, 50.0, 0.5);
        net.addLoadToGround(1, 25.0);

        CircuitNetwork.NodeResult[] res = net.solve();
        assertEquals(50.0, res[0].voltage(), EPS);
        assertEquals(0.0, res[0].current(), EPS);
        assertEquals(0.0, res[1].voltage(), EPS);
        assertEquals(0.0, res[1].current(), EPS);
    }

    @Test
    void thermalModelHeatsUnderPowerAndCoolsAtRest() {
        double t = ThermalModel.AMBIENT_TEMP_C;
        for (int i = 0; i < 200; i++) {
            t = ThermalModel.step(t, 100.0, 2.0, 15.0, 0.05);
        }
        assertTrue(t > 40.0, "Component should heat up under 100W load");

        double cooled = t;
        for (int i = 0; i < 400; i++) {
            cooled = ThermalModel.step(cooled, 0.0, 2.0, 15.0, 0.05);
        }
        assertTrue(cooled < t, "Component should cool down when unpowered");
    }
}
