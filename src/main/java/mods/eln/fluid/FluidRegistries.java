package mods.eln.fluid;

import mods.eln.ElnMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Isolated Forge DeferredRegister declarations for the Fluid module:
 * ELN fluids ({@code hot_water}, {@code cold_water}, {@code gasoline}, {@code diesel}, {@code steam}),
 * their buckets/blocks, plus {@code fluid_tank} and {@code fluid_pipe}.
 */
public final class FluidRegistries {
    private static final ResourceLocation HOT_STILL = new ResourceLocation(ElnMod.MOD_ID, "block/fluids/hot_water_still");
    private static final ResourceLocation HOT_FLOW = new ResourceLocation(ElnMod.MOD_ID, "block/fluids/hot_water_flow");
    private static final ResourceLocation COLD_STILL = new ResourceLocation(ElnMod.MOD_ID, "block/fluids/cold_water_still");
    private static final ResourceLocation COLD_FLOW = new ResourceLocation(ElnMod.MOD_ID, "block/fluids/cold_water_flow");
    private static final ResourceLocation WATER_GRAY_STILL = new ResourceLocation("minecraft", "block/water_still");
    private static final ResourceLocation WATER_GRAY_FLOW = new ResourceLocation("minecraft", "block/water_flow");

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.FLUIDS, ElnMod.MOD_ID);
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ElnMod.MOD_ID);

    // --- FluidTypes ---
    public static final RegistryObject<FluidType> HOT_WATER_TYPE = registerFluidType(
            "hot_water", 333, 1000, 1000, HOT_STILL, HOT_FLOW, 0xFFFFFFFF);
    public static final RegistryObject<FluidType> COLD_WATER_TYPE = registerFluidType(
            "cold_water", 288, 1000, 1000, COLD_STILL, COLD_FLOW, 0xFFFFFFFF);
    public static final RegistryObject<FluidType> GASOLINE_TYPE = registerFluidType(
            "gasoline", 293, 745, 600, WATER_GRAY_STILL, WATER_GRAY_FLOW, 0xFFE8C85A);
    public static final RegistryObject<FluidType> DIESEL_TYPE = registerFluidType(
            "diesel", 293, 830, 1200, WATER_GRAY_STILL, WATER_GRAY_FLOW, 0xFF9E6B2B);
    public static final RegistryObject<FluidType> STEAM_TYPE = registerFluidType(
            "steam", 373, -500, 200, WATER_GRAY_STILL, WATER_GRAY_FLOW, 0xFFE8E8E8);

    // --- Fluids (Still + Flowing) ---
    public static final RegistryObject<FlowingFluid> HOT_WATER = FLUIDS.register(
            "hot_water", () -> new ForgeFlowingFluid.Source(FluidRegistries.HOT_WATER_PROPS));
    public static final RegistryObject<FlowingFluid> FLOWING_HOT_WATER = FLUIDS.register(
            "flowing_hot_water", () -> new ForgeFlowingFluid.Flowing(FluidRegistries.HOT_WATER_PROPS));

    public static final RegistryObject<FlowingFluid> COLD_WATER = FLUIDS.register(
            "cold_water", () -> new ForgeFlowingFluid.Source(FluidRegistries.COLD_WATER_PROPS));
    public static final RegistryObject<FlowingFluid> FLOWING_COLD_WATER = FLUIDS.register(
            "flowing_cold_water", () -> new ForgeFlowingFluid.Flowing(FluidRegistries.COLD_WATER_PROPS));

    public static final RegistryObject<FlowingFluid> GASOLINE = FLUIDS.register(
            "gasoline", () -> new ForgeFlowingFluid.Source(FluidRegistries.GASOLINE_PROPS));
    public static final RegistryObject<FlowingFluid> FLOWING_GASOLINE = FLUIDS.register(
            "flowing_gasoline", () -> new ForgeFlowingFluid.Flowing(FluidRegistries.GASOLINE_PROPS));

    public static final RegistryObject<FlowingFluid> DIESEL = FLUIDS.register(
            "diesel", () -> new ForgeFlowingFluid.Source(FluidRegistries.DIESEL_PROPS));
    public static final RegistryObject<FlowingFluid> FLOWING_DIESEL = FLUIDS.register(
            "flowing_diesel", () -> new ForgeFlowingFluid.Flowing(FluidRegistries.DIESEL_PROPS));

    public static final RegistryObject<FlowingFluid> STEAM = FLUIDS.register(
            "steam", () -> new ForgeFlowingFluid.Source(FluidRegistries.STEAM_PROPS));
    public static final RegistryObject<FlowingFluid> FLOWING_STEAM = FLUIDS.register(
            "flowing_steam", () -> new ForgeFlowingFluid.Flowing(FluidRegistries.STEAM_PROPS));

    // --- Liquid Blocks ---
    public static final RegistryObject<LiquidBlock> HOT_WATER_BLOCK = registerLiquidBlock("hot_water", HOT_WATER);
    public static final RegistryObject<LiquidBlock> COLD_WATER_BLOCK = registerLiquidBlock("cold_water", COLD_WATER);
    public static final RegistryObject<LiquidBlock> GASOLINE_BLOCK = registerLiquidBlock("gasoline", GASOLINE);
    public static final RegistryObject<LiquidBlock> DIESEL_BLOCK = registerLiquidBlock("diesel", DIESEL);
    public static final RegistryObject<LiquidBlock> STEAM_BLOCK = registerLiquidBlock("steam", STEAM);

    // --- Buckets ---
    public static final RegistryObject<Item> HOT_WATER_BUCKET = registerBucket("hot_water_bucket", HOT_WATER);
    public static final RegistryObject<Item> COLD_WATER_BUCKET = registerBucket("cold_water_bucket", COLD_WATER);
    public static final RegistryObject<Item> GASOLINE_BUCKET = registerBucket("gasoline_bucket", GASOLINE);
    public static final RegistryObject<Item> DIESEL_BUCKET = registerBucket("diesel_bucket", DIESEL);
    public static final RegistryObject<Item> STEAM_BUCKET = registerBucket("steam_bucket", STEAM);

    // --- Fluid Properties ---
    public static final ForgeFlowingFluid.Properties HOT_WATER_PROPS = new ForgeFlowingFluid.Properties(
            HOT_WATER_TYPE, HOT_WATER, FLOWING_HOT_WATER).bucket(HOT_WATER_BUCKET).block(HOT_WATER_BLOCK);
    public static final ForgeFlowingFluid.Properties COLD_WATER_PROPS = new ForgeFlowingFluid.Properties(
            COLD_WATER_TYPE, COLD_WATER, FLOWING_COLD_WATER).bucket(COLD_WATER_BUCKET).block(COLD_WATER_BLOCK);
    public static final ForgeFlowingFluid.Properties GASOLINE_PROPS = new ForgeFlowingFluid.Properties(
            GASOLINE_TYPE, GASOLINE, FLOWING_GASOLINE).bucket(GASOLINE_BUCKET).block(GASOLINE_BLOCK);
    public static final ForgeFlowingFluid.Properties DIESEL_PROPS = new ForgeFlowingFluid.Properties(
            DIESEL_TYPE, DIESEL, FLOWING_DIESEL).bucket(DIESEL_BUCKET).block(DIESEL_BLOCK);
    public static final ForgeFlowingFluid.Properties STEAM_PROPS = new ForgeFlowingFluid.Properties(
            STEAM_TYPE, STEAM, FLOWING_STEAM).bucket(STEAM_BUCKET).block(STEAM_BLOCK);

    // --- Fluid Tank & Pipe ---
    public static final RegistryObject<Block> FLUID_TANK_BLOCK = BLOCKS.register(
            "fluid_tank",
            () -> new FluidTankBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 4.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> FLUID_TANK_ITEM = ITEMS.register(
            "fluid_tank",
            () -> new BlockItem(FLUID_TANK_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<FluidTankBlockEntity>> FLUID_TANK_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "fluid_tank",
                    () -> BlockEntityType.Builder.of(FluidTankBlockEntity::new, FLUID_TANK_BLOCK.get()).build(null)
            );

    public static final RegistryObject<Block> FLUID_PIPE_BLOCK = BLOCKS.register(
            "fluid_pipe",
            () -> new FluidPipeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5f, 3.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Item> FLUID_PIPE_ITEM = ITEMS.register(
            "fluid_pipe",
            () -> new BlockItem(FLUID_PIPE_BLOCK.get(), new Item.Properties())
    );

    public static final RegistryObject<BlockEntityType<FluidPipeBlockEntity>> FLUID_PIPE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    "fluid_pipe",
                    () -> BlockEntityType.Builder.of(FluidPipeBlockEntity::new, FLUID_PIPE_BLOCK.get()).build(null)
            );

    private FluidRegistries() {
    }

    private static RegistryObject<FluidType> registerFluidType(
            String name,
            int temperatureK,
            int density,
            int viscosity,
            ResourceLocation stillTex,
            ResourceLocation flowTex,
            int tintArgb
    ) {
        return FLUID_TYPES.register(name, () -> new FluidType(
                FluidType.Properties.create()
                        .temperature(temperatureK)
                        .density(density)
                        .viscosity(viscosity)
                        .canSwim(density > 0)
                        .canDrown(density > 0)
        ) {
            @Override
            public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                consumer.accept(new IClientFluidTypeExtensions() {
                    @Override
                    public ResourceLocation getStillTexture() {
                        return stillTex;
                    }

                    @Override
                    public ResourceLocation getFlowingTexture() {
                        return flowTex;
                    }

                    @Override
                    public int getTintColor() {
                        return tintArgb;
                    }
                });
            }
        });
    }

    private static RegistryObject<LiquidBlock> registerLiquidBlock(String name, Supplier<FlowingFluid> fluid) {
        return BLOCKS.register(name, () -> new LiquidBlock(
                fluid,
                BlockBehaviour.Properties.copy(Blocks.WATER).noLootTable()
        ));
    }

    private static RegistryObject<Item> registerBucket(String name, Supplier<FlowingFluid> fluid) {
        return ITEMS.register(name, () -> new BucketItem(
                fluid,
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)
        ));
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
