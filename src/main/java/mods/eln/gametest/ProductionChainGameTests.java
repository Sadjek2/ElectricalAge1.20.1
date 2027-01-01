package mods.eln.gametest;

import mods.eln.ElnMod;
import mods.eln.blocks.LampBlock;
import mods.eln.blocks.SwitchBlock;
import mods.eln.breaker.BreakerRegistries;
import mods.eln.breaker.ElectricalBreakerBlock;
import mods.eln.core.ModRegistries;
import mods.eln.node.ElnNodeBlockEntity;
import mods.eln.node.WorldCircuitManager;
import mods.eln.perf.TickPerformanceMonitor;
import mods.eln.storagebattery.StorageBatteryBlockEntity;
import mods.eln.storagebattery.StorageBatteryRegistries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

/**
 * Forge GameTests verifying full ElectricalAge production chains and TPS stress performance
 * monitored via {@link TickPerformanceMonitor} and the {@code /eln perf} server command.
 */
@GameTestHolder(ElnMod.MOD_ID)
@PrefixGameTestTemplate(false)
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ProductionChainGameTests {
    private static final String TEMPLATE = "empty_5x5";
    private static final double MAX_ALLOWED_AVG_MS = 50.0;

    private ProductionChainGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        event.register(ProductionChainGameTests.class);
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void dcGeneratorSwitchCableLampChain(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(0, 1, 2);
        BlockPos switchPos = new BlockPos(1, 1, 2);
        BlockPos cablePos = new BlockPos(2, 1, 2);
        BlockPos lampPos = new BlockPos(3, 1, 2);

        helper.setBlock(genPos, ModRegistries.DC_GENERATOR_BLOCK.get());
        helper.setBlock(switchPos, ModRegistries.SWITCH_BLOCK.get().defaultBlockState()
                .setValue(SwitchBlock.FACING, Direction.EAST)
                .setValue(SwitchBlock.CLOSED, true));
        helper.setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get());
        helper.setBlock(lampPos, ModRegistries.LAMP_BLOCK.get());

        helper.runAfterDelay(12, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() > 40.0,
                    "Expected lamp > 40 V through closed switch chain, got "
                            + (lampBe != null ? lampBe.getVoltage() : "null"));
            helper.assertBlockProperty(lampPos, LampBlock.LIT, true);

            BlockState opened = helper.getBlockState(switchPos).setValue(SwitchBlock.CLOSED, false);
            helper.setBlock(switchPos, opened);
            if (helper.getBlockEntity(switchPos) instanceof ElnNodeBlockEntity swBe) {
                WorldCircuitManager.refreshConnections(helper.getLevel(), swBe);
            }
        });

        helper.runAfterDelay(26, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() < 1.0,
                    "Expected lamp < 1 V after opening switch, got "
                            + (lampBe != null ? lampBe.getVoltage() : "null"));
            helper.assertBlockProperty(lampPos, LampBlock.LIT, false);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void dcGeneratorBreakerLampChain(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(0, 1, 2);
        BlockPos breakerPos = new BlockPos(1, 1, 2);
        BlockPos cablePos = new BlockPos(2, 1, 2);
        BlockPos lampPos = new BlockPos(3, 1, 2);

        helper.setBlock(genPos, ModRegistries.DC_GENERATOR_BLOCK.get());
        helper.setBlock(breakerPos, BreakerRegistries.ELECTRICAL_BREAKER_BLOCK.get().defaultBlockState()
                .setValue(ElectricalBreakerBlock.FACING, Direction.EAST));
        helper.setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get());
        helper.setBlock(lampPos, ModRegistries.LAMP_BLOCK.get());

        helper.runAfterDelay(15, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() > 40.0,
                    "Expected lamp > 40 V through electrical breaker, got "
                            + (lampBe != null ? lampBe.getVoltage() : "null"));
            helper.assertBlockProperty(lampPos, LampBlock.LIT, true);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 140)
    public static void dcGeneratorChargesStorageBatteryChain(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(1, 1, 2);
        BlockPos cablePos = new BlockPos(2, 1, 2);
        BlockPos batPos = new BlockPos(3, 1, 2);

        helper.setBlock(genPos, ModRegistries.DC_GENERATOR_BLOCK.get());
        helper.setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get());
        helper.setBlock(batPos, StorageBatteryRegistries.STORAGE_BATTERY_LV_BLOCK.get());

        helper.runAfterDelay(25, () -> {
            helper.assertTrue(helper.getBlockEntity(batPos) instanceof StorageBatteryBlockEntity,
                    "Expected StorageBatteryBlockEntity at " + batPos);
            StorageBatteryBlockEntity batBe = (StorageBatteryBlockEntity) helper.getBlockEntity(batPos);
            double voltage = batBe.getCore().getTerminalVoltage();
            helper.assertTrue(voltage > 1.0,
                    "Expected LV storage battery voltage > 1 V while charging, got " + voltage);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 140)
    public static void tpsStressTestAndPerfCommand(GameTestHelper helper) {
        TickPerformanceMonitor.reset();

        // Build a dense 5x5 powered mesh inside empty_5x5
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                BlockPos pos = new BlockPos(x, 1, z);
                if (x == 0 && z == 0) {
                    helper.setBlock(pos, ModRegistries.DC_GENERATOR_BLOCK.get());
                } else if (x == 4 && z == 4) {
                    helper.setBlock(pos, ModRegistries.LAMP_BLOCK.get());
                } else {
                    helper.setBlock(pos, ModRegistries.COPPER_CABLE_BLOCK.get());
                }
            }
        }

        helper.runAfterDelay(25, () -> {
            Map<String, TickPerformanceMonitor.Snapshot> snapshots = TickPerformanceMonitor.getSnapshots();
            helper.assertTrue(!snapshots.isEmpty(),
                    "Expected TickPerformanceMonitor to record subsystem timings under stress test");
            for (TickPerformanceMonitor.Snapshot snap : snapshots.values()) {
                helper.assertTrue(snap.samples() > 0,
                        "Expected > 0 samples for subsystem " + snap.subsystem());
                helper.assertTrue(snap.avgMs() < MAX_ALLOWED_AVG_MS,
                        "Subsystem " + snap.subsystem() + " avg tick " + snap.avgMs() + " ms exceeded 50 ms budget");
            }

            CommandSourceStack source = helper.getLevel().getServer().createCommandSourceStack();
            int result = helper.getLevel().getServer().getCommands()
                    .performPrefixedCommand(source, "eln perf");
            helper.assertTrue(result >= 1,
                    "Expected /eln perf command to succeed (>= 1), got " + result);
            helper.succeed();
        });
    }

    private static ElnNodeBlockEntity getElnNode(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos) instanceof ElnNodeBlockEntity be ? be : null;
    }
}
