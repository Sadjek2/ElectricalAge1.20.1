package mods.eln.advanced;

import mods.eln.sim.ElectricalConnection;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.mna.component.VoltageSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvancedCoresTest {

    private static Simulator newSimulator() {
        Simulator sim = new Simulator(0.05, 0.05, 50, 0.0025);
        sim.init();
        return sim;
    }

    private static IDestructible flagDestructible(AtomicBoolean flag) {
        return new IDestructible() {
            @Override
            public void destruct() {
                flag.set(true);
            }

            @Override
            public String describe() {
                return "test_advanced";
            }
        };
    }

    @Test
    void arcFurnaceSmeltsAndHeatsAt800V() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("arc_src", srcLoad, null).setVoltage(800.0);

        ArcFurnaceCore core = new ArcFurnaceCore(() -> 0.5);
        core.setActive(true, 15_000.0);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 40; i++) {
            sim.step();
        }
        assertTrue(core.consumeCompletedRecipe(), "Expected 10kW arc furnace to complete 15kJ recipe in ~2s");
        assertTrue(core.getRelativeTemperatureC() > 0.0);
    }

    @Test
    void fabricatorCompletesCraftAt200V() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("fab_src", srcLoad, null).setVoltage(200.0);

        FabricatorCore core = new FabricatorCore(() -> 0.5);
        core.setActive(true, 2_000.0);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 25; i++) {
            sim.step();
        }
        assertTrue(core.consumeCompletedCraft(), "Expected 2kW fabricator to complete 2kJ craft in ~1.25s");
    }

    @Test
    void autoMinerAccumulatesEnergyAndCanBeDisabled() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("miner_src", srcLoad, null).setVoltage(200.0);

        AutoMinerCore core = new AutoMinerCore(() -> 0.5);
        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 45; i++) {
            sim.step();
        }
        assertTrue(core.tryConsumeMineEnergy());

        core.setEnabled(false);
        sim.step();
        assertEquals(0.0, core.getLastPowerW(), 1e-6);
    }

    @Test
    void eggIncubatorHatchesAt50V() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("egg_src", srcLoad, null).setVoltage(50.0);

        EggIncubatorCore core = new EggIncubatorCore(() -> 0.5);
        core.setHasEggs(true);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        core.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, core.getPortLoad()));

        for (int i = 0; i < 220; i++) {
            sim.step();
        }
        assertTrue(core.tryConsumeHatchedEgg(), "Expected 200W incubator to hatch 2kJ egg in ~11s");
    }

    @Test
    void treeResinCollectorAccumulatesOnlyOnLogs() {
        TreeResinCollectorCore core = new TreeResinCollectorCore(10.0);
        core.tick(25.0, false);
        assertEquals(0, core.getResinCount());

        core.tick(25.0, true);
        assertEquals(2, core.getResinCount());
        assertEquals(2, core.harvestAll());
        assertEquals(0, core.getResinCount());
    }

    @Test
    void turretAndTeleporterChargeAndConsumeBuffer() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("hv_src", srcLoad, null).setVoltage(800.0);

        TurretCore turret = new TurretCore(() -> 0.5);
        TeleporterCore teleporter = new TeleporterCore(() -> 0.5);

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        turret.attachToSimulator(sim);
        teleporter.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, turret.getPortLoad()));
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, teleporter.getPortLoad()));

        for (int i = 0; i < 160; i++) {
            sim.step();
        }

        assertTrue(turret.tryFire(0.5));
        assertFalse(turret.tryFire(0.5), "Cooldown should block immediate second shot");
        assertTrue(teleporter.tryConsumeTeleportEnergy());
    }

    @Test
    void floodlightAndFestiveLightsRespectVoltageAndOvervoltage() {
        Simulator sim = newSimulator();
        ElectricalLoad srcLoad = new ElectricalLoad();
        srcLoad.setSerialResistance(0.0125);
        VoltageSource src = new VoltageSource("light_src", srcLoad, null).setVoltage(50.0);

        FloodlightCore tree = new FloodlightCore(FloodlightCore.LightSpec.CHRISTMAS_TREE, () -> 0.5);
        FloodlightCore flood = new FloodlightCore(FloodlightCore.LightSpec.BASIC_FLOODLIGHT, () -> 0.5);
        AtomicBoolean destroyed = new AtomicBoolean(false);
        flood.setDestructible(flagDestructible(destroyed));

        sim.addElectricalLoad(srcLoad);
        sim.addElectricalComponent(src);
        tree.attachToSimulator(sim);
        flood.attachToSimulator(sim);
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, tree.getPortLoad()));
        sim.addElectricalComponent(new ElectricalConnection(srcLoad, flood.getPortLoad()));

        sim.step();
        assertTrue(tree.isLit());
        assertTrue(flood.isLit());

        src.setVoltage(200.0); // 4x overvoltage
        for (int i = 0; i < 200 && !destroyed.get(); i++) {
            sim.step();
        }
        assertTrue(destroyed.get());
        assertFalse(flood.isLit());
    }
}
