package mods.eln.client.ponder;

import mods.eln.blocks.CopperCableBlock;
import mods.eln.blocks.FuelGeneratorBlock;
import mods.eln.core.ModRegistries;
import mods.eln.fluid.FluidPipeBlock;
import mods.eln.fluid.FluidRegistries;
import mods.eln.lighting.LampSocketBlock;
import mods.eln.lighting.LampSocketVariant;
import mods.eln.lighting.LightingRegistries;
import mods.eln.thermal.HeatFurnaceBlock;
import mods.eln.thermal.HeatTurbineBlock;
import mods.eln.thermal.ThermalHeatExchangerBlock;
import mods.eln.thermal.ThermalRegistries;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * Interactive 3D Create Ponder scenes for key ElectricalAge subsystems.
 */
public final class ElnPonderScenes {
    private ElnPonderScenes() {
    }

    public static void thermalPowerChain(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("thermal_power_chain", "Heat Furnace, Turbine & Heat Exchanger");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos furnacePos = util.grid().at(1, 1, 3);
        BlockPos hotCablePos = util.grid().at(2, 1, 3);
        BlockPos turbinePos = util.grid().at(3, 1, 3);
        BlockPos coldCablePos = util.grid().at(4, 1, 3);
        BlockPos exchangerPos = util.grid().at(5, 1, 3);
        BlockPos tankTopPos = util.grid().at(5, 3, 3);
        BlockPos pipeTopPos = util.grid().at(5, 2, 3);
        BlockPos wirePos = util.grid().at(3, 1, 4);

        scene.world().setBlock(furnacePos, ThermalRegistries.HEAT_FURNACE_BLOCK.get().defaultBlockState()
                .setValue(HeatFurnaceBlock.FACING, Direction.WEST), false);
        scene.world().setBlock(hotCablePos, ThermalRegistries.THERMAL_CABLE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(turbinePos, ThermalRegistries.HEAT_TURBINE_200V_BLOCK.get().defaultBlockState()
                .setValue(HeatTurbineBlock.FACING, Direction.SOUTH), false);
        scene.world().setBlock(coldCablePos, ThermalRegistries.THERMAL_CABLE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(exchangerPos, ThermalRegistries.THERMAL_HEAT_EXCHANGER_BLOCK.get().defaultBlockState()
                .setValue(ThermalHeatExchangerBlock.FACING, Direction.EAST), false);
        scene.world().setBlock(pipeTopPos, FluidRegistries.FLUID_PIPE_BLOCK.get().defaultBlockState()
                .setValue(FluidPipeBlock.DOWN, true)
                .setValue(FluidPipeBlock.UP, true), false);
        scene.world().setBlock(tankTopPos, FluidRegistries.FLUID_TANK_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(wirePos, ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState(), false);

        scene.idle(10);
        scene.world().showSection(util.select().position(furnacePos), Direction.DOWN);
        scene.world().showSection(util.select().position(hotCablePos), Direction.DOWN);
        scene.world().showSection(util.select().position(turbinePos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(70)
                .text("Heat Furnace sends thermal energy from its back port through Thermal Cable to the Turbine's hot side.")
                .pointAt(util.vector().topOf(hotCablePos))
                .colored(PonderPalette.RED)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(wirePos), Direction.NORTH);
        scene.overlay().showText(60)
                .text("Electrical power is output from the front and back faces of the Heat Turbine.")
                .pointAt(util.vector().centerOf(wirePos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);

        scene.world().showSection(util.select().position(coldCablePos), Direction.DOWN);
        scene.world().showSection(util.select().position(exchangerPos), Direction.DOWN);
        scene.world().showSection(util.select().position(pipeTopPos), Direction.DOWN);
        scene.world().showSection(util.select().position(tankTopPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(80)
                .text("Connect the Thermal Heat Exchanger's back port to the Turbine's cold side to maintain ΔT and generate electricity.")
                .pointAt(util.vector().topOf(exchangerPos))
                .colored(PonderPalette.BLUE)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);
        scene.markAsFinished();
    }

    public static void fluidClosedLoop(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fluid_closed_loop", "Fluid Tank Auto-Output & Pipes");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos tankPos = util.grid().at(3, 1, 3);
        BlockPos pipeUpPos = util.grid().at(3, 2, 3);
        BlockPos exchangerPos = util.grid().at(3, 3, 3);
        BlockPos pipeSidePos = util.grid().at(4, 1, 3);

        scene.world().setBlock(tankPos, FluidRegistries.FLUID_TANK_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(pipeUpPos, FluidRegistries.FLUID_PIPE_BLOCK.get().defaultBlockState()
                .setValue(FluidPipeBlock.DOWN, true)
                .setValue(FluidPipeBlock.UP, true), false);
        scene.world().setBlock(exchangerPos, ThermalRegistries.THERMAL_HEAT_EXCHANGER_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(pipeSidePos, FluidRegistries.FLUID_PIPE_BLOCK.get().defaultBlockState()
                .setValue(FluidPipeBlock.WEST, true), false);

        scene.world().showSection(util.select().position(tankPos), Direction.DOWN);
        scene.world().showSection(util.select().position(pipeUpPos), Direction.DOWN);
        scene.world().showSection(util.select().position(exchangerPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showControls(util.vector().topOf(tankPos), Pointing.DOWN, 60)
                .rightClick()
                .whileSneaking();
        scene.overlay().showText(75)
                .text("Shift + Right-Click a specific face of a Fluid Tank with an empty hand to toggle Auto-Output only on that face.")
                .pointAt(util.vector().topOf(tankPos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(85);

        scene.world().showSection(util.select().position(pipeSidePos), Direction.WEST);
        scene.overlay().showText(75)
                .text("Other faces without Auto-Output freely accept returning fluid (such as cooled Cold Water) without fighting the output.")
                .pointAt(util.vector().centerOf(pipeSidePos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void fuelGeneratorGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fuel_generator_guide", "Gasoline Fuel Generator");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos genPos = util.grid().at(3, 1, 3);
        BlockPos pipePos = util.grid().at(2, 1, 3);
        BlockPos cablePos = util.grid().at(4, 1, 3);

        scene.world().setBlock(genPos, ModRegistries.FUEL_GENERATOR_50V_BLOCK.get().defaultBlockState()
                .setValue(FuelGeneratorBlock.FACING, Direction.SOUTH), false);
        scene.world().setBlock(pipePos, FluidRegistries.FLUID_PIPE_BLOCK.get().defaultBlockState()
                .setValue(FluidPipeBlock.EAST, true), false);
        scene.world().setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState(), false);

        scene.world().showSection(util.select().position(genPos), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showControls(util.vector().topOf(genPos), Pointing.DOWN, 60)
                .rightClick()
                .withItem(new ItemStack(FluidRegistries.GASOLINE_BUCKET.get()));
        scene.overlay().showText(70)
                .text("Refuel the Fuel Generator with Gasoline (or compatible light fuels) via buckets, GUI slot, or Fluid Pipes.")
                .pointAt(util.vector().topOf(genPos))
                .colored(PonderPalette.OUTPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().position(pipePos), Direction.EAST);
        scene.world().showSection(util.select().position(cablePos), Direction.WEST);
        scene.world().modifyBlock(genPos, s -> s.setValue(FuelGeneratorBlock.POWERED, true), false);

        scene.overlay().showText(70)
                .text("Toggle ON via GUI or Shift + Right-Click. Keep load between 50% and 110% for peak fuel efficiency.")
                .pointAt(util.vector().centerOf(cablePos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(75);
        scene.markAsFinished();
    }

    public static void lightingWirelessGuide(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("lighting_wireless_guide", "Lamp Supply & Wireless Sockets");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos supplyPos = util.grid().at(2, 1, 3);
        BlockPos cablePos = util.grid().at(1, 1, 3);
        BlockPos socket1Pos = util.grid().at(4, 1, 2);
        BlockPos socket2Pos = util.grid().at(4, 1, 4);

        scene.world().setBlock(supplyPos, LightingRegistries.LAMP_SUPPLY_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(cablePos, ModRegistries.COPPER_CABLE_BLOCK.get().defaultBlockState(), false);
        scene.world().setBlock(socket1Pos, LightingRegistries.SOCKET_BLOCKS.get(LampSocketVariant.CLASSIC).get()
                .defaultBlockState().setValue(LampSocketBlock.FACE, AttachFace.FLOOR), false);
        scene.world().setBlock(socket2Pos, LightingRegistries.SOCKET_BLOCKS.get(LampSocketVariant.SIMPLE).get()
                .defaultBlockState().setValue(LampSocketBlock.FACE, AttachFace.FLOOR), false);

        Selection all = util.select().fromTo(1, 1, 2, 4, 1, 4);
        scene.world().showSection(all, Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(70)
                .text("Power the Lamp Supply with 50V or 200V cables. It manages 3 wireless lighting channels.")
                .pointAt(util.vector().topOf(supplyPos))
                .colored(PonderPalette.INPUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);

        scene.overlay().showControls(util.vector().topOf(socket1Pos), Pointing.DOWN, 55)
                .rightClick()
                .withItem(new ItemStack(LightingRegistries.BULB_ITEMS.values().iterator().next().get()));
        scene.world().modifyBlock(socket1Pos, s -> s.setValue(LampSocketBlock.LIT, true).setValue(LampSocketBlock.LIGHT_LEVEL, 14), false);
        scene.world().modifyBlock(socket2Pos, s -> s.setValue(LampSocketBlock.LIT, true).setValue(LampSocketBlock.LIGHT_LEVEL, 14), false);

        scene.overlay().showText(75)
                .text("Insert compatible bulbs into Lamp Sockets and set them to Lamp Supply mode on matching channel names.")
                .pointAt(util.vector().topOf(socket2Pos))
                .colored(PonderPalette.GREEN)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }
}
