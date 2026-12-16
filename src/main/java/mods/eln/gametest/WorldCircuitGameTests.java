package mods.eln.gametest;

import mods.eln.ElnMod;
import mods.eln.blocks.LampBlock;
import mods.eln.blocks.SwitchBlock;
import mods.eln.core.ModRegistries;
import mods.eln.node.ElnNodeBlockEntity;
import mods.eln.node.WorldCircuitManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Forge GameTests verifying {@link WorldCircuitManager}, {@link ElnNodeBlockEntity},
 * {@code FACING} rotation, chunk unload/reload lifecycle, and {@code DestructionQueue}
 * inside a live {@link net.minecraft.server.level.ServerLevel}.
 */
@GameTestHolder(ElnMod.MOD_ID)
@PrefixGameTestTemplate(false)
@Mod.EventBusSubscriber(modid = ElnMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WorldCircuitGameTests {
    private static final String TEMPLATE = "empty_5x5";

    private WorldCircuitGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        event.register(WorldCircuitGameTests.class);
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void placeAndRemoveNodesInServerLevel(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(1, 1, 2);
        BlockPos cablePos = new BlockPos(2, 1, 2);
        BlockPos lampPos = new BlockPos(3, 1, 2);

        helper.setBlock(genPos, ModRegistries.DC_GENERATOR_BLOCK.get());
        helper.setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get());
        helper.setBlock(lampPos, ModRegistries.LAMP_BLOCK.get());

        helper.runAfterDelay(10, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() > 40.0,
                    "Expected lamp voltage > 40 V when connected, got " + (lampBe != null ? lampBe.getVoltage() : "null"));
            helper.assertBlockProperty(lampPos, LampBlock.LIT, true);

            // Remove middle cable and verify circuit disconnects
            helper.setBlock(cablePos, Blocks.AIR);
        });

        helper.runAfterDelay(22, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() < 1.0,
                    "Expected lamp voltage < 1 V after cable removal, got " + (lampBe != null ? lampBe.getVoltage() : "null"));
            helper.assertBlockProperty(lampPos, LampBlock.LIT, false);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void rotateFacingRebuildsConnections(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(1, 1, 2);
        BlockPos switchPos = new BlockPos(2, 1, 2);
        BlockPos lampPos = new BlockPos(3, 1, 2);

        helper.setBlock(genPos, ModRegistries.DC_GENERATOR_BLOCK.get());
        helper.setBlock(switchPos, ModRegistries.SWITCH_BLOCK.get().defaultBlockState()
                .setValue(SwitchBlock.FACING, Direction.NORTH)
                .setValue(SwitchBlock.CLOSED, true));
        helper.setBlock(lampPos, ModRegistries.LAMP_BLOCK.get());

        helper.runAfterDelay(10, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() < 1.0,
                    "Expected lamp voltage < 1 V when switch faces NORTH (perpendicular), got "
                            + (lampBe != null ? lampBe.getVoltage() : "null"));

            // Rotate switch to EAST so it bridges WEST <-> EAST
            BlockState rotated = helper.getBlockState(switchPos).setValue(SwitchBlock.FACING, Direction.EAST);
            helper.setBlock(switchPos, rotated);
            if (helper.getBlockEntity(switchPos) instanceof ElnNodeBlockEntity swBe) {
                WorldCircuitManager.refreshConnections(helper.getLevel(), swBe);
            }
        });

        helper.runAfterDelay(22, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() > 40.0,
                    "Expected lamp voltage > 40 V after rotating switch EAST, got "
                            + (lampBe != null ? lampBe.getVoltage() : "null"));
            helper.assertBlockProperty(lampPos, LampBlock.LIT, true);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void chunkUnloadAndReloadPreservesCircuit(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(1, 1, 2);
        BlockPos cablePos = new BlockPos(2, 1, 2);
        BlockPos lampPos = new BlockPos(3, 1, 2);

        helper.setBlock(genPos, ModRegistries.DC_GENERATOR_BLOCK.get());
        helper.setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get());
        helper.setBlock(lampPos, ModRegistries.LAMP_BLOCK.get());

        helper.runAfterDelay(10, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() > 40.0,
                    "Expected energized lamp before chunk unload");

            if (helper.getBlockEntity(genPos) instanceof ElnNodeBlockEntity genBe) genBe.onChunkUnloaded();
            if (helper.getBlockEntity(cablePos) instanceof ElnNodeBlockEntity cabBe) cabBe.onChunkUnloaded();
            lampBe.onChunkUnloaded();
        });

        helper.runAfterDelay(18, () -> {
            // Re-register as on chunk reload
            if (helper.getBlockEntity(genPos) instanceof ElnNodeBlockEntity genBe) genBe.onLoad();
            if (helper.getBlockEntity(cablePos) instanceof ElnNodeBlockEntity cabBe) cabBe.onLoad();
            if (helper.getBlockEntity(lampPos) instanceof ElnNodeBlockEntity lampBe) lampBe.onLoad();
        });

        helper.runAfterDelay(30, () -> {
            ElnNodeBlockEntity lampBe = getElnNode(helper, lampPos);
            helper.assertTrue(lampBe != null && lampBe.getVoltage() > 40.0,
                    "Expected lamp voltage > 40 V after chunk reload, got "
                            + (lampBe != null ? lampBe.getVoltage() : "null"));
            helper.assertBlockProperty(lampPos, LampBlock.LIT, true);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void overvoltageTriggersDestructionQueue(GameTestHelper helper) {
        BlockPos genPos = new BlockPos(1, 1, 2);
        BlockPos cablePos = new BlockPos(2, 1, 2);

        helper.setBlock(genPos, ModRegistries.DC_GENERATOR_BLOCK.get());
        helper.setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get());

        if (helper.getBlockEntity(genPos) instanceof ElnNodeBlockEntity genBe) {
            genBe.setConfiguredVoltage(300.0);
        }

        helper.succeedWhen(() -> helper.assertBlock(
                cablePos,
                block -> block == Blocks.AIR,
                "Expected 50V copper cable to be destroyed by DestructionQueue under 300V overvoltage"
        ));
    }

    private static ElnNodeBlockEntity getElnNode(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos) instanceof ElnNodeBlockEntity be ? be : null;
    }
}
