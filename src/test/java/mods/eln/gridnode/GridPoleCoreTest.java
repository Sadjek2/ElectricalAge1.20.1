package mods.eln.gridnode;

import mods.eln.cable.HvCableTier;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class GridPoleCoreTest {
    @Test
    void overheadLineAndStepDownTransformerDeliverPowerOver96Blocks() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);

        GridPoleCore sourcePole = new GridPoleCore(GridPoleVariant.DIRECT_UTILITY_POLE);
        GridPoleCore relayTower = new GridPoleCore(GridPoleVariant.TRANSMISSION_TOWER);
        GridPoleCore stepDownPole = new GridPoleCore(GridPoleVariant.UTILITY_POLE_TRANSFORMER);

        sourcePole.attachToSimulator(sim);
        relayTower.attachToSimulator(sim);
        stepDownPole.attachToSimulator(sim);

        // 3200 V source into direct pole ground port
        VoltageSource vSrc = new VoltageSource("grid_src", sourcePole.getGroundPortLoad(), null);
        vSrc.setVoltage(3200.0);
        sim.addElectricalComponent(vSrc);

        // Two 48-block overhead spans (total 96 blocks)
        double rSpan = GridPoleCore.computeSpanResistance(HvCableTier.VHV_3200V, 48.0);
        ElectricalConnection span1 = new ElectricalConnection(sourcePole.getElectricalLoad(), relayTower.getElectricalLoad());
        span1.setResistance(rSpan);
        ElectricalConnection span2 = new ElectricalConnection(relayTower.getElectricalLoad(), stepDownPole.getElectricalLoad());
        span2.setResistance(rSpan);
        sim.addElectricalComponent(span1);
        sim.addElectricalComponent(span2);

        // 800 V load on secondary (4:1 step-down from 3200 V -> 800 V)
        Resistor load = new Resistor(stepDownPole.getGroundPortLoad(), null);
        load.setResistance(100.0); // ~8 A, ~6.4 kW
        sim.addElectricalComponent(load);

        for (int i = 0; i < 40; i++) {
            sim.step();
        }

        assertEquals(3200.0, sourcePole.getGridVoltageV(), 2.0);
        assertEquals(3200.0, stepDownPole.getGridVoltageV(), 20.0);
        assertEquals(800.0, stepDownPole.getGroundVoltageV(), 10.0);
        assertNull(relayTower.getGroundPortLoad());
    }

    @Test
    void overVoltageTripsGridPoleWatchdog() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        GridPoleCore pole = new GridPoleCore(GridPoleVariant.UTILITY_POLE, () -> 0.5);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        pole.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "test-pole";
            }
        });

        VoltageSource src = new VoltageSource("ov", pole.getElectricalLoad(), null);
        src.setVoltage(80000.0); // > 51200 V * 1.3
        pole.attachToSimulator(sim);
        sim.addElectricalComponent(src);

        for (int i = 0; i < 40 && !destroyed.get(); i++) {
            sim.step();
        }
        assertTrue(destroyed.get(), "Grid pole watchdog must trip above 51.2 kV limit");
    }

    @Test
    void catenaryMathComputesSagAndNonCrossingPairs() {
        var a = new GridCatenaryMath.Vec3d(0.0, 4.0, 0.0);
        var b = new GridCatenaryMath.Vec3d(40.0, 4.0, 0.0);
        List<GridCatenaryMath.Vec3d> pts = GridCatenaryMath.computeCatenaryPoints(a, b, 16);
        assertEquals(17, pts.size());
        assertEquals(4.0, pts.get(0).y(), 1e-6);
        assertEquals(4.0, pts.get(16).y(), 1e-6);
        assertTrue(pts.get(8).y() < 3.5, "Midpoint must sag downward");

        // Non-crossing pairs
        var pA = new GridCatenaryMath.Vec3d(0, 4, -1);
        var gA = new GridCatenaryMath.Vec3d(0, 4, 1);
        var pB = new GridCatenaryMath.Vec3d(20, 4, 1);
        var gB = new GridCatenaryMath.Vec3d(20, 4, -1);
        var pair = GridCatenaryMath.selectNonCrossingPairs(pA, gA, pB, gB);
        // Should pair (0,-1)->(20,-1) and (0,1)->(20,1)
        assertEquals(-1.0, pair.end1().z(), 1e-6);
        assertEquals(1.0, pair.end2().z(), 1e-6);

        // Rotation check: 180 deg around (0.5, y, 0.5)
        var rot = GridCatenaryMath.rotateBlockSpacePoint(0.25, 4.0, 1.2, 180);
        assertEquals(0.75, rot.x(), 1e-6);
        assertEquals(-0.2, rot.z(), 1e-6);
    }
}
