package mods.eln.cooling;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalConnection;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.VoltageSource;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ThermalDissipatorCoreTest {
    private static final double CALL_PERIOD = 0.05;
    private static final double ELECTRICAL_PERIOD = 0.05;
    private static final int OVERSAMPLING = 50;
    private static final double THERMAL_PERIOD = 0.0025;

    private static Simulator createSimulator() {
        Simulator sim = new Simulator(CALL_PERIOD, ELECTRICAL_PERIOD, OVERSAMPLING, THERMAL_PERIOD);
        sim.init();
        return sim;
    }

    private static IDestructible countingDestructible(AtomicInteger counter) {
        return new IDestructible() {
            @Override
            public void destruct() {
                counter.incrementAndGet();
            }

            @Override
            public String describe() {
                return "TestDissipator";
            }
        };
    }

    private static ThermalLoad createHeatedSlowLoad(double initialTempRelC) {
        ThermalLoad load = new ThermalLoad(initialTempRelC, 10.0, 0.05, 10.0);
        load.setAsSlow();
        return load;
    }

    @Test
    void passiveDissipatorCoolsHeatedNodeFasterThanAmbientAlone() {
        Simulator isolatedSim = createSimulator();
        ThermalLoad isolatedNode = createHeatedSlowLoad(100.0);
        isolatedSim.addThermalLoad(isolatedNode);

        Simulator cooledSim = createSimulator();
        ThermalLoad cooledNode = createHeatedSlowLoad(100.0);
        ThermalDissipatorCore passive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        cooledSim.addThermalLoad(cooledNode);
        passive.attachToSimulator(cooledSim);
        ThermalConnection tConn = new ThermalConnection(cooledNode, passive.getThermalLoad());
        cooledSim.addThermalConnection(tConn);

        for (int i = 0; i < 40; i++) {
            isolatedSim.step();
            cooledSim.step();
        }

        assertTrue(passive.getTemperatureCelsius() > 0.0,
                "Passive dissipator should absorb heat from connected node");
        assertTrue(cooledNode.getTemperature() < isolatedNode.getTemperature(),
                "Heated node with passive dissipator should cool faster than isolated node");
        assertFalse(passive.isDestroyed());
    }

    @Test
    void activeDissipatorUnder50VCoolsSignificantlyFasterThanUnpowered() {
        Simulator unpoweredSim = createSimulator();
        ThermalLoad unpoweredHotNode = createHeatedSlowLoad(100.0);
        ThermalDissipatorCore unpoweredActive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);
        unpoweredSim.addThermalLoad(unpoweredHotNode);
        unpoweredActive.attachToSimulator(unpoweredSim);
        unpoweredSim.addThermalConnection(new ThermalConnection(unpoweredHotNode, unpoweredActive.getThermalLoad()));

        Simulator poweredSim = createSimulator();
        ThermalLoad poweredHotNode = createHeatedSlowLoad(100.0);
        ThermalDissipatorCore poweredActive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);
        poweredSim.addThermalLoad(poweredHotNode);
        poweredActive.attachToSimulator(poweredSim);
        poweredSim.addThermalConnection(new ThermalConnection(poweredHotNode, poweredActive.getThermalLoad()));

        ElectricalLoad sourcePin = new ElectricalLoad();
        sourcePin.setSerialResistance(0.0125);
        VoltageSource source = new VoltageSource("fan50V", sourcePin, null);
        source.setVoltage(50.0);
        ElectricalConnection eConn = new ElectricalConnection(sourcePin, poweredActive.getElectricalLoad());
        poweredSim.addElectricalLoad(sourcePin);
        poweredSim.addElectricalComponent(source);
        poweredSim.addElectricalComponent(eConn);

        for (int i = 0; i < 60; i++) {
            unpoweredSim.step();
            poweredSim.step();
        }

        assertEquals(50.0, poweredActive.getVoltage(), 0.1);
        assertEquals(1.0, poweredActive.getPoweredFactor(), 0.01);
        double expectedActiveRp = 1.0 / (1.0 / ThermalDissipatorCore.ACTIVE_THERMAL_RP
                + 1.0 / ThermalDissipatorCore.ACTIVE_ELECTRICAL_TO_THERMAL_RP);
        assertEquals(expectedActiveRp, poweredActive.getEffectiveRp(), 1e-3);

        assertTrue(poweredHotNode.getTemperature() < unpoweredHotNode.getTemperature(),
                "50V active dissipator should cool connected hot node faster than 0V dissipator");
        assertFalse(poweredActive.isDestroyed());
    }

    @Test
    void activeDissipatorHasNoActiveCoolingBoostAtZeroVolts() {
        Simulator sim = createSimulator();
        ThermalDissipatorCore active = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);
        active.attachToSimulator(sim);
        active.setTemperatureCelsius(60.0);

        ElectricalLoad sourcePin = new ElectricalLoad();
        sourcePin.setSerialResistance(0.0125);
        VoltageSource zeroSource = new VoltageSource("fan0V", sourcePin, null);
        zeroSource.setVoltage(0.0);
        ElectricalConnection eConn = new ElectricalConnection(sourcePin, active.getElectricalLoad());
        sim.addElectricalLoad(sourcePin);
        sim.addElectricalComponent(zeroSource);
        sim.addElectricalComponent(eConn);

        for (int i = 0; i < 20; i++) {
            sim.step();
        }

        assertEquals(0.0, active.getVoltage(), 1e-6);
        assertEquals(0.0, active.getPoweredFactor(), 1e-6);
        assertEquals(ThermalDissipatorCore.ACTIVE_THERMAL_RP, active.getEffectiveRp(), 1e-6);
    }

    @Test
    void voltageWatchdogTripsOnOvervoltageInProductionSimulator() {
        Simulator sim = createSimulator();
        AtomicInteger destructCount = new AtomicInteger(0);
        ThermalDissipatorCore active = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);
        active.setDestructible(countingDestructible(destructCount));
        active.attachToSimulator(sim);

        ElectricalLoad sourcePin = new ElectricalLoad();
        sourcePin.setSerialResistance(0.0125);
        VoltageSource overVoltage = new VoltageSource("overV", sourcePin, null);
        overVoltage.setVoltage(100.0);
        ElectricalConnection eConn = new ElectricalConnection(sourcePin, active.getElectricalLoad());
        sim.addElectricalLoad(sourcePin);
        sim.addElectricalComponent(overVoltage);
        sim.addElectricalComponent(eConn);

        for (int i = 0; i < 200 && !active.isDestroyed(); i++) {
            sim.step();
        }

        assertTrue(active.isDestroyed(), "VoltageWatchdog should trip at 100V (> 1.3 * 50V)");
        assertEquals(1, destructCount.get(), "DestructionQueue should invoke destruct() exactly once");
    }

    @Test
    void thermalWatchdogTripsOnOverheatInProductionSimulator() {
        Simulator sim = createSimulator();
        AtomicInteger destructCount = new AtomicInteger(0);
        ThermalDissipatorCore passive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        passive.setDestructible(countingDestructible(destructCount));
        passive.attachToSimulator(sim);

        // Keep temperature well above PASSIVE_WARM_LIMIT_REL_C (200°C)
        for (int i = 0; i < 400 && !passive.isDestroyed(); i++) {
            passive.setTemperatureCelsius(260.0);
            sim.step();
        }

        assertTrue(passive.isDestroyed(), "ThermalWatchdog should trip when temperature exceeds warmLimit");
        assertEquals(1, destructCount.get(), "DestructionQueue should invoke destruct() exactly once");
    }

    @Test
    void detachFromSimulatorCleansUpAllLoadsComponentsAndProcesses() {
        Simulator sim = createSimulator();
        ThermalDissipatorCore passive = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.PASSIVE, () -> 1.0);
        ThermalDissipatorCore active = new ThermalDissipatorCore(ThermalDissipatorCore.Mode.ACTIVE, () -> 1.0);

        passive.attachToSimulator(sim);
        active.attachToSimulator(sim);
        sim.step();

        assertTrue(sim.isRegistered(active.getElectricalLoad()));

        passive.detachFromSimulator(sim);
        active.detachFromSimulator(sim);

        assertFalse(sim.isRegistered(active.getElectricalLoad()));
        assertDoesNotThrow(() -> {
            for (int i = 0; i < 10; i++) {
                sim.step();
            }
        });
    }

    @Test
    void directionalThermalConnectionRoutingExcludesVerticalAndActiveElectricalFaces() {
        // Passive: all horizontal directions accepted, vertical directions rejected
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            assertFalse(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.PASSIVE, facing, Direction.UP));
            assertFalse(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.PASSIVE, facing, Direction.DOWN));
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                assertTrue(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                        ThermalDissipatorCore.Mode.PASSIVE, facing, dir),
                        "Passive dissipator should accept thermal connection in horizontal direction " + dir);
            }
        }

        // Active: only horizontal directions perpendicular to facing are accepted
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            assertFalse(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.ACTIVE, facing, Direction.UP));
            assertFalse(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.ACTIVE, facing, Direction.DOWN));
            assertFalse(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.ACTIVE, facing, facing),
                    "Active dissipator should reject thermal connection on front electrical face " + facing);
            assertFalse(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.ACTIVE, facing, facing.getOpposite()),
                    "Active dissipator should reject thermal connection on back electrical face " + facing.getOpposite());
            assertTrue(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.ACTIVE, facing, facing.getClockWise()),
                    "Active dissipator should accept thermal connection on side face " + facing.getClockWise());
            assertTrue(ThermalDissipatorBlockEntity.acceptsThermalConnection(
                    ThermalDissipatorCore.Mode.ACTIVE, facing, facing.getCounterClockWise()),
                    "Active dissipator should accept thermal connection on side face " + facing.getCounterClockWise());
        }
    }
}
