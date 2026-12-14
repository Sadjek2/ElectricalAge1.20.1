package mods.eln.mechanical;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.Resistor;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MechanicalGeneratorCoreTest {

    private static Simulator createTestSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.0025);
        sim.init();
        return sim;
    }

    @Test
    void targetVoltageIsLinearWithRads() {
        MechanicalGeneratorCore core = new MechanicalGeneratorCore();
        assertEquals(0.0, core.computeTargetVoltage(0.0), 1e-9);
        assertEquals(100.0, core.computeTargetVoltage(50.0), 1e-6);
        assertEquals(200.0, core.computeTargetVoltage(100.0), 1e-6);
    }

    @Test
    void generatorConvertsShaftEnergyIntoElectricalPowerAndLossHeat() {
        Simulator sim = createTestSimulator();

        ShaftElement dummyElement = new ShaftElement() {
            private ShaftNetwork net;

            @Override
            public double getShaftMass() {
                return 20.0;
            }

            @Override
            public List<ShaftDirection> getShaftConnectivity() {
                return List.of(ShaftDirection.EAST, ShaftDirection.WEST);
            }

            @Override
            public ShaftNetwork getShaft(ShaftDirection dir) {
                return net;
            }

            @Override
            public void setShaft(ShaftDirection dir, ShaftNetwork net) {
                this.net = net;
            }

            @Override
            public ShaftElement getNeighborElement(ShaftDirection dir) {
                return null;
            }

            @Override
            public boolean isShaftElementDestructing() {
                return false;
            }
        };

        ShaftNetwork shaft = new ShaftNetwork(dummyElement, dummyElement.getShaftConnectivity());
        dummyElement.setShaft(ShaftDirection.EAST, shaft);
        shaft.setRads(100.0); // E = 0.5 * 20 * 100^2 = 100_000 J
        double initialEnergy = shaft.getEnergy();

        MechanicalGeneratorCore core = new MechanicalGeneratorCore();
        core.setShaft(shaft);
        core.attachToSimulator(sim);

        ElectricalLoad externalLoad = new ElectricalLoad();
        externalLoad.setSerialResistance(0.025);
        Resistor loadResistor = new Resistor(externalLoad, null).setResistance(100.0);
        ElectricalConnection conn = new ElectricalConnection(core.getInputLoad(), externalLoad);

        sim.addElectricalLoad(externalLoad);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(conn);

        double initialTemp = core.getTemperatureC();
        for (int i = 0; i < 20; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }

        // At ~100 rad/s, voltage is ~190-200V across ~100 Ohm -> ~2A, ~350-400W
        assertTrue(externalLoad.getVoltage() > 150.0, "Expected load voltage > 150V, got " + externalLoad.getVoltage());
        assertTrue(core.getPower() > 200.0, "Expected generated power > 200W, got " + core.getPower());
        assertTrue(shaft.getEnergy() < initialEnergy, "Shaft energy should decrease as power is generated");
        assertTrue(core.getTemperatureC() > initialTemp, "Efficiency losses should heat up the generator");

        sim.removeElectricalComponent(conn);
        sim.removeElectricalComponent(loadResistor);
        sim.removeElectricalLoad(externalLoad);
        core.detachFromSimulator(sim);
        sim.stop();
    }

    @Test
    void stationaryShaftProducesZeroVoltage() {
        Simulator sim = createTestSimulator();
        MechanicalGeneratorCore core = new MechanicalGeneratorCore();
        ShaftNetwork shaft = new ShaftNetwork();
        core.setShaft(shaft);
        core.attachToSimulator(sim);

        for (int i = 0; i < 5; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }

        assertEquals(0.0, core.getVoltage(), 1e-4);
        assertEquals(0.0, core.getSourceVoltage(), 1e-4);
        assertEquals(PhysicalConstant.ambientTemperatureCelsius, core.getTemperatureC(), 1e-3);

        core.detachFromSimulator(sim);
        sim.stop();
    }

    @Test
    void thermalWatchdogTriggersDestructibleOnOverheat() {
        Simulator sim = createTestSimulator();
        AtomicBoolean destroyed = new AtomicBoolean(false);
        MechanicalGeneratorCore core = new MechanicalGeneratorCore();
        core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "TestMechanicalGenerator";
            }
        });
        core.attachToSimulator(sim);

        // Force temperature well above max limit (~150 C abs -> 130 C rel)
        core.setRelativeTemperatureC(250.0);
        for (int i = 0; i < 40 && !destroyed.get(); i++) {
            core.postSimulatorStep(0.05);
        }

        assertTrue(destroyed.get(), "ThermalWatchdog should trigger destructible callback on sustained overheat");
        core.detachFromSimulator(sim);
        sim.stop();
    }

    private static ShaftElement createDummyShaftElement(double mass) {
        return new ShaftElement() {
            private ShaftNetwork net;

            @Override
            public double getShaftMass() {
                return mass;
            }

            @Override
            public List<ShaftDirection> getShaftConnectivity() {
                return List.of(ShaftDirection.EAST, ShaftDirection.WEST);
            }

            @Override
            public ShaftNetwork getShaft(ShaftDirection dir) {
                return net;
            }

            @Override
            public void setShaft(ShaftDirection dir, ShaftNetwork net) {
                this.net = net;
            }

            @Override
            public ShaftElement getNeighborElement(ShaftDirection dir) {
                return null;
            }

            @Override
            public boolean isShaftElementDestructing() {
                return false;
            }
        };
    }

    private record GeneratorRunResult(double mechanicalExtracted, double electricalDelivered, double deltaTempC) {
    }

    private static GeneratorRunResult runGeneratorWithSimulator(Simulator sim, int ticks) {
        ShaftElement dummy = createDummyShaftElement(50.0);
        ShaftNetwork shaft = new ShaftNetwork(dummy, dummy.getShaftConnectivity());
        dummy.setShaft(ShaftDirection.EAST, shaft);
        shaft.setRads(100.0);
        double initialEnergy = shaft.getEnergy();

        MechanicalGeneratorCore core = new MechanicalGeneratorCore();
        core.setShaft(shaft);
        core.attachToSimulator(sim);

        ElectricalLoad externalLoad = new ElectricalLoad();
        externalLoad.setSerialResistance(0.025);
        Resistor loadResistor = new Resistor(externalLoad, null).setResistance(50.0);
        ElectricalConnection conn = new ElectricalConnection(core.getInputLoad(), externalLoad);

        sim.addElectricalLoad(externalLoad);
        sim.addElectricalComponent(loadResistor);
        sim.addElectricalComponent(conn);

        double initialTemp = core.getTemperatureC();
        double electricalDelivered = 0.0;
        for (int i = 0; i < ticks; i++) {
            sim.step();
            core.postSimulatorStep(0.05);
            electricalDelivered += core.getPower() * 0.05;
        }
        double deltaTemp = core.getTemperatureC() - initialTemp;
        double mechanicalExtracted = initialEnergy - shaft.getEnergy();

        sim.removeElectricalComponent(conn);
        sim.removeElectricalComponent(loadResistor);
        sim.removeElectricalLoad(externalLoad);
        core.detachFromSimulator(sim);
        sim.stop();

        return new GeneratorRunResult(mechanicalExtracted, electricalDelivered, deltaTemp);
    }

    @Test
    void energyConservationAndConsistentHeatAcrossOversamplingConfigs() {
        Simulator simSingle = new Simulator(0.05, 0.05, 1, 0.0025);
        simSingle.init();
        GeneratorRunResult singleResult = runGeneratorWithSimulator(simSingle, 20);

        Simulator simProd = new Simulator(0.05, 0.05, 50, 0.0025);
        simProd.init();
        GeneratorRunResult prodResult = runGeneratorWithSimulator(simProd, 20);

        Simulator simSubstep = new Simulator(0.05, 0.001, 50, 0.0025);
        simSubstep.init();
        GeneratorRunResult substepResult = runGeneratorWithSimulator(simSubstep, 20);

        double eta = MechanicalGeneratorCore.DEFAULT_EFFICIENCY;
        double expectedLossEnergy = prodResult.electricalDelivered() * (1.0 - eta) / eta;

        // Conservation of energy: mechanicalExtracted >= electricalDelivered + lossEnergy (+ drag)
        assertTrue(prodResult.electricalDelivered() > 100.0, "Generator should deliver electrical energy");
        assertTrue(
                prodResult.mechanicalExtracted() >= prodResult.electricalDelivered() + expectedLossEnergy - 1e-6,
                "Mechanical energy extracted must cover electrical delivered + thermal loss"
        );
        // Drag over 20 ticks at <=100 rad/s is <= 40 J (plus up to 1 boundary electrical sub-step from float precision)
        assertEquals(
                prodResult.electricalDelivered() / eta,
                prodResult.mechanicalExtracted(),
                100.0,
                "Extracted mechanical energy should match E_elec / eta + drag"
        );

        // No 50x overheating when electricalProcess runs 50 times per tick
        assertEquals(
                singleResult.deltaTempC(),
                substepResult.deltaTempC(),
                singleResult.deltaTempC() * 0.10,
                "50x electrical sub-stepping must not cause 50x thermal overheating"
        );
        assertEquals(
                singleResult.deltaTempC(),
                prodResult.deltaTempC(),
                singleResult.deltaTempC() * 0.05,
                "Production Simulator(0.05, 0.05, 50, 0.0025) heat must match single-step heat"
        );
    }
}
