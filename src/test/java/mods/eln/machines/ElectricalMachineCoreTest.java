package mods.eln.machines;

import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ElectricalMachineCoreTest {
    @Test
    void nominalResistancesMatch50VAnd200VTiers() {
        assertEquals(12.5, ElectricalMachineTier.LV_50V.nominalResistanceOhm(), 1e-9);
        assertEquals(20.0, ElectricalMachineTier.MV_200V.nominalResistanceOhm(), 1e-9);
    }

    @Test
    void idleMachineDrawsNoPowerAndActiveMachineCompletesRecipeAtNominalPower() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        ElectricalMachineCore core = new ElectricalMachineCore(MachineVariant.MACERATOR_50V);
        VoltageSource source = new VoltageSource("src", core.getElectricalLoad(), null);
        source.setVoltage(50.0);

        core.attachToSimulator(sim);
        sim.addElectricalComponent(source);

        // Idle: high impedance
        core.configureRecipe(false, 0.0, false);
        sim.step();
        assertEquals(0, core.postSimulatorStep(0.05));
        assertEquals(0.0, core.getPowerW(), 1e-6);

        // Active: 4000 J recipe at 200 W = 20 s = 400 ticks of 0.05 s
        core.configureRecipe(true, 4000.0, true);
        int totalCompleted = 0;
        for (int i = 0; i < 400; i++) {
            sim.step();
            totalCompleted += core.postSimulatorStep(0.05);
        }
        assertEquals(1, totalCompleted, "4000 J at 200 W must complete in 20.0 s");
        assertEquals(200.0, core.getPowerW(), 0.5);
    }

    @Test
    void mv200VMachineProcessesAt2000W() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        ElectricalMachineCore core = new ElectricalMachineCore(MachineVariant.COMPRESSOR_200V);
        VoltageSource source = new VoltageSource("src", core.getElectricalLoad(), null);
        source.setVoltage(200.0);

        core.attachToSimulator(sim);
        sim.addElectricalComponent(source);

        // 2000 J recipe at 2000 W = 1.0 s = 20 ticks
        core.configureRecipe(true, 2000.0, true);
        int totalCompleted = 0;
        for (int i = 0; i < 20; i++) {
            sim.step();
            totalCompleted += core.postSimulatorStep(0.05);
        }
        assertEquals(1, totalCompleted, "2000 J at 2000 W must complete in 1.0 s");
        assertEquals(2000.0, core.getPowerW(), 2.0);
    }

    @Test
    void boostersScaleSpeedAndEfficiencyAndClampAtFive() {
        ElectricalMachineCore core = new ElectricalMachineCore(MachineVariant.PLATE_MACHINE_50V);
        core.setBoosterCount(10);
        assertEquals(5, core.getBoosterCount());
        assertEquals(Math.pow(ElectricalMachineCore.BOOSTER_SPEED_UP, 5), core.getSpeedUp(), 1e-9);
        assertEquals(Math.pow(ElectricalMachineCore.BOOSTER_EFFICIENCY, 5), core.getEfficiency(), 1e-9);
    }

    @Test
    void overVoltageTripsWatchdog() {
        Simulator sim = new Simulator(0.05, 0.05, 1, 0.05);
        ElectricalMachineCore core = new ElectricalMachineCore(MachineVariant.MAGNETIZER_50V);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        core.setDestructible(new IDestructible() {
            @Override
            public void destruct() {
                destroyed.set(true);
            }

            @Override
            public String describe() {
                return "test-magnetizer";
            }
        });

        VoltageSource source = new VoltageSource("src", core.getElectricalLoad(), null);
        source.setVoltage(90.0);

        core.attachToSimulator(sim);
        sim.addElectricalComponent(source);

        for (int i = 0; i < 40 && !destroyed.get(); i++) {
            sim.step();
            core.postSimulatorStep(0.05);
        }
        assertTrue(destroyed.get(), "Over-voltage above 1.3 * 50V must trip VoltageWatchdog");
    }
}
