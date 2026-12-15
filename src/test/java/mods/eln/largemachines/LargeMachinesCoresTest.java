package mods.eln.largemachines;

import mods.eln.mechanical.ShaftDirection;
import mods.eln.mechanical.ShaftElement;
import mods.eln.mechanical.ShaftNetwork;
import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LargeMachinesCoresTest {

    private static Simulator newSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    private static ShaftNetwork newShaftNetwork(double mass) {
        return new ShaftNetwork(new ShaftElement() {
            private ShaftNetwork net;

            @Override
            public double getShaftMass() { return mass; }

            @Override
            public List<ShaftDirection> getShaftConnectivity() { return List.of(); }

            @Override
            public ShaftNetwork getShaft(ShaftDirection dir) { return net; }

            @Override
            public void setShaft(ShaftDirection dir, ShaftNetwork net) { this.net = net; }

            @Override
            public ShaftElement getNeighborElement(ShaftDirection dir) { return null; }

            @Override
            public boolean isShaftElementDestructing() { return false; }
        }, ShaftDirection.NORTH);
    }

    @Test
    void gridSwitchControls51kVTransmission() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.05);
        VoltageSource src = new VoltageSource("grid_src", srcLoad, null).setVoltage(50_000.0);

        ElectricalLoad rLoadNode = new ElectricalLoad();
        rLoadNode.setSerialResistance(0.0125);
        Resistor rLoad = new Resistor(rLoadNode, null).setResistance(1000.0);

        GridSwitchCore sw = new GridSwitchCore(() -> 0.5);
        sw.setManualClosed(true);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        sim.addElectricalLoad(rLoadNode);
        sim.addElectricalComponent(rLoad);
        sw.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, sw.getLeftLoad()));
        sim.addElectricalComponent(new ElectricalConnection(sw.getRightLoad(), rLoadNode));

        sim.step();
        assertTrue(rLoadNode.getVoltage() > 49_000.0);

        sw.setManualClosed(false);
        sim.step();
        assertFalse(sw.isClosed());
        assertTrue(rLoadNode.getVoltage() < 1.0);
    }

    @Test
    void gridTransformerStepsDown120kVTo30kV() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.05);
        VoltageSource src = new VoltageSource("xfmr_src", srcLoad, null).setVoltage(120_000.0);

        ElectricalLoad loadNode = new ElectricalLoad();
        loadNode.setSerialResistance(0.0125);
        Resistor rLoad = new Resistor(loadNode, null).setResistance(1000.0);

        GridTransformerCore xfmr = new GridTransformerCore(() -> 0.5);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        sim.addElectricalLoad(loadNode);
        sim.addElectricalComponent(rLoad);
        xfmr.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, xfmr.getPrimaryLoad()));
        sim.addElectricalComponent(new ElectricalConnection(xfmr.getSecondaryLoad(), loadNode));

        sim.step();
        assertEquals(30_000.0, loadNode.getVoltage(), 200.0);
    }

    @Test
    void largeTurbinesAndRadialMotorAccelerateShaft() {
        for (LargeTurbineCore.Kind kind : LargeTurbineCore.Kind.values()) {
            LargeTurbineCore core = new LargeTurbineCore(kind);
            String fuel = kind == LargeTurbineCore.Kind.LARGE_STEAM_TURBINE ? "eln:steam" : "eln:gasoline";
            core.getTank().fill(fuel, 1000, false);
            ShaftNetwork shaft = newShaftNetwork(kind.shaftMass());
            core.step(1.0, shaft);
            assertTrue(core.getLastMechanicalPowerW() > 0.0);
            assertTrue(shaft.getRads() > 0.0);
        }
    }

    @Test
    void largeWindTurbineAndShaftMotorOperateAtNominalVoltage() {
        Simulator sim = newSimulator();
        LargeWindTurbineCore wind = new LargeWindTurbineCore(() -> 0.5);
        wind.setWindFactor(1.0);
        ElectricalLoad windLoad = new ElectricalLoad();
        windLoad.setSerialResistance(0.0125);
        Resistor windR = new Resistor(windLoad, null).setResistance(20.0);

        sim.addElectricalLoad(windLoad);
        sim.addElectricalComponent(windR);
        wind.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(wind.getPortLoad(), windLoad));

        ElectricalLoad motorSrcLoad = new ElectricalLoad();
        motorSrcLoad.setSerialResistance(0.0125);
        VoltageSource motorSrc = new VoltageSource("motor_src", motorSrcLoad, null).setVoltage(800.0);
        LargeShaftMotorCore motor = new LargeShaftMotorCore(() -> 0.5);
        ShaftNetwork shaft = newShaftNetwork(10.0);
        motor.setShaft(shaft);

        sim.addElectricalLoad(motorSrcLoad);
        sim.addElectricalComponent(motorSrc);
        motor.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(motorSrcLoad, motor.getPortLoad()));

        for (int i = 0; i < 10; i++) {
            sim.step();
        }
        assertTrue(windLoad.getVoltage() > 190.0);
        assertTrue(shaft.getRads() > 10.0);
    }
}
