package mods.eln.client.model;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import mods.eln.ElnMod;
import mods.eln.blocks.CopperCableVisualState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.IDynamicBakedModel;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Dynamic {@link BakedModel} and Forge {@link IGeometryLoader} for {@code eln:copper_cable}.
 * <p>
 * Bakes all cable part geometries during {@code ModelEvent.RegisterGeometryLoaders} using
 * Forge's active {@link ModelBaker} and atlas {@code spriteGetter}, and assembles quads from
 * {@link CopperCableVisualState} in {@link ModelData}.
 */
public class CopperCableBakedModel implements IDynamicBakedModel {
    public record PartKey(ResourceLocation model, int xRot, int yRot) {}

    public static final ResourceLocation CORE = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_core");
    public static final ResourceLocation CAP = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_cap");
    public static final ResourceLocation ARM = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_arm");
    public static final ResourceLocation ARM_EAST = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_arm_east");
    public static final ResourceLocation UP = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_up");
    public static final ResourceLocation WALL_UP = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_wall_up");
    public static final ResourceLocation WALL_FLOOR = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_wall_floor");
    public static final ResourceLocation WALL_CORNER = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_wall_corner");
    public static final ResourceLocation WALL_SIDE_FLOOR_LEFT = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_wall_side_floor_left");
    public static final ResourceLocation WALL_SIDE_FLOOR_RIGHT = new ResourceLocation(ElnMod.MOD_ID, "block/copper_cable_wall_side_floor_right");

    private static final String DEFAULT_PREFIX = "copper_cable";
    private static final String HV_PREFIX = "hv_cable";

    private static final List<ResourceLocation> PART_MODELS = List.of(
            CORE, CAP, ARM, ARM_EAST, UP,
            WALL_UP, WALL_FLOOR, WALL_CORNER, WALL_SIDE_FLOOR_LEFT, WALL_SIDE_FLOOR_RIGHT,
            resolvePartModel(CORE, HV_PREFIX),
            resolvePartModel(ARM, HV_PREFIX),
            resolvePartModel(ARM_EAST, HV_PREFIX),
            resolvePartModel(UP, HV_PREFIX),
            resolvePartModel(WALL_UP, HV_PREFIX),
            resolvePartModel(WALL_FLOOR, HV_PREFIX),
            resolvePartModel(WALL_CORNER, HV_PREFIX),
            resolvePartModel(WALL_SIDE_FLOOR_LEFT, HV_PREFIX),
            resolvePartModel(WALL_SIDE_FLOOR_RIGHT, HV_PREFIX)
    );

    public static ResourceLocation resolvePartModel(ResourceLocation baseModel, String partPrefix) {
        if (baseModel.equals(CAP) || DEFAULT_PREFIX.equals(partPrefix)) {
            return baseModel;
        }
        String path = baseModel.getPath().replace("block/copper_cable_", "block/" + partPrefix + "_");
        return new ResourceLocation(baseModel.getNamespace(), path);
    }

    private static final Set<PartKey> REQUIRED_KEYS = collectRequiredKeys();

    private final TextureAtlasSprite particleSprite;
    private final boolean useAmbientOcclusion;
    private final boolean isGui3d;
    private final boolean usesBlockLight;
    private final ItemOverrides overrides;
    private final Map<PartKey, BakedModel> bakedParts;

    public CopperCableBakedModel(
            TextureAtlasSprite particleSprite,
            boolean useAmbientOcclusion,
            boolean isGui3d,
            boolean usesBlockLight,
            ItemOverrides overrides,
            Map<PartKey, BakedModel> bakedParts
    ) {
        this.particleSprite = particleSprite;
        this.useAmbientOcclusion = useAmbientOcclusion;
        this.isGui3d = isGui3d;
        this.usesBlockLight = usesBlockLight;
        this.overrides = overrides;
        this.bakedParts = bakedParts;
    }

    public static Set<PartKey> getRequiredKeys() {
        return REQUIRED_KEYS;
    }

    public static List<ResourceLocation> getPartModels() {
        return PART_MODELS;
    }

    public static final class Loader implements IGeometryLoader<UnbakedGeometry> {
        @Override
        public UnbakedGeometry read(JsonObject jsonObject, JsonDeserializationContext deserializationContext) {
            String prefix = jsonObject.has("part_prefix")
                    ? jsonObject.get("part_prefix").getAsString()
                    : DEFAULT_PREFIX;
            return new UnbakedGeometry(prefix);
        }
    }

    public static final class UnbakedGeometry implements IUnbakedGeometry<UnbakedGeometry> {
        private final String partPrefix;

        public UnbakedGeometry() {
            this(DEFAULT_PREFIX);
        }

        public UnbakedGeometry(String partPrefix) {
            this.partPrefix = partPrefix == null || partPrefix.isBlank() ? DEFAULT_PREFIX : partPrefix;
        }

        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> modelGetter, IGeometryBakingContext context) {
            for (ResourceLocation id : PART_MODELS) {
                UnbakedModel part = modelGetter.apply(id);
                if (part != null) {
                    part.resolveParents(modelGetter);
                }
            }
        }

        @Override
        public BakedModel bake(
                IGeometryBakingContext context,
                ModelBaker baker,
                Function<Material, TextureAtlasSprite> spriteGetter,
                ModelState modelState,
                ItemOverrides overrides,
                ResourceLocation modelLocation
        ) {
            Map<PartKey, BakedModel> bakedParts = new HashMap<>(REQUIRED_KEYS.size() * 2);
            for (PartKey key : REQUIRED_KEYS) {
                ResourceLocation targetModel = resolvePartModel(key.model(), partPrefix);
                BakedModel baked = baker.bake(targetModel, BlockModelRotation.by(key.xRot(), key.yRot()), spriteGetter);
                if (baked != null) {
                    bakedParts.put(key, baked);
                }
            }
            TextureAtlasSprite particle = spriteGetter.apply(context.getMaterial("particle"));
            return new CopperCableBakedModel(
                    particle,
                    context.useAmbientOcclusion(),
                    context.isGui3d(),
                    context.useBlockLight(),
                    overrides,
                    bakedParts
            );
        }
    }

    @Override
    public @NotNull ModelData getModelData(
            @NotNull BlockAndTintGetter level,
            @NotNull BlockPos pos,
            @NotNull BlockState state,
            @NotNull ModelData modelData
    ) {
        CopperCableVisualState vis = CopperCableVisualState.compute(level, pos, state);
        return modelData.derive().with(CopperCableVisualState.MODEL_PROPERTY, vis).build();
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(
            @Nullable BlockState state,
            @Nullable Direction side,
            @NotNull RandomSource rand,
            @NotNull ModelData extraData,
            @Nullable RenderType renderType
    ) {
        CopperCableVisualState vis = extraData.get(CopperCableVisualState.MODEL_PROPERTY);
        if (vis == null) {
            vis = CopperCableVisualState.defaultFor(state);
        }

        List<PartKey> activeKeys = selectPartKeys(vis);
        List<BakedQuad> quads = new ArrayList<>();
        for (PartKey key : activeKeys) {
            BakedModel part = bakedParts.get(key);
            if (part != null) {
                quads.addAll(part.getQuads(state, side, rand, ModelData.EMPTY, renderType));
            }
        }
        return quads;
    }

    /**
     * Selects the exact pre-baked part keys for the given {@link CopperCableVisualState},
     * preserving 100% visual parity with the original multipart rules.
     */
    public static List<PartKey> selectPartKeys(CopperCableVisualState vis) {
        List<PartKey> keys = new ArrayList<>(8);
        Direction facing = vis.facing();

        switch (facing) {
            case NORTH -> {
                keys.add(new PartKey(CORE, 90, 180));
                if (vis.terminal()) {
                    keys.add(new PartKey(CAP, 90, 180));
                }
                if (vis.hasConnection(Direction.SOUTH)) {
                    keys.add(vis.floorTransition()
                            ? new PartKey(WALL_FLOOR, 0, 0)
                            : new PartKey(UP, 90, 180));
                }
                if (vis.hasConnection(Direction.EAST)) {
                    keys.add(vis.sideFloorRight()
                            ? new PartKey(WALL_SIDE_FLOOR_RIGHT, 0, 0)
                            : new PartKey(ARM_EAST, 270, 0));
                }
                if (vis.hasConnection(Direction.WEST)) {
                    keys.add(vis.sideFloorLeft()
                            ? new PartKey(WALL_SIDE_FLOOR_LEFT, 0, 0)
                            : new PartKey(ARM_EAST, 90, 180));
                }
                if (vis.hasConnection(Direction.UP)) {
                    keys.add(new PartKey(ARM, 270, 0));
                }
                if (vis.hasConnection(Direction.DOWN)) {
                    keys.add(new PartKey(ARM, 90, 180));
                }
            }
            case SOUTH -> {
                keys.add(new PartKey(CORE, 90, 0));
                if (vis.terminal()) {
                    keys.add(new PartKey(CAP, 90, 0));
                }
                if (vis.hasConnection(Direction.NORTH)) {
                    keys.add(vis.floorTransition()
                            ? new PartKey(WALL_FLOOR, 0, 180)
                            : new PartKey(UP, 90, 0));
                }
                if (vis.hasConnection(Direction.EAST)) {
                    keys.add(vis.sideFloorLeft()
                            ? new PartKey(WALL_SIDE_FLOOR_LEFT, 0, 180)
                            : new PartKey(ARM_EAST, 90, 0));
                }
                if (vis.hasConnection(Direction.WEST)) {
                    keys.add(vis.sideFloorRight()
                            ? new PartKey(WALL_SIDE_FLOOR_RIGHT, 0, 180)
                            : new PartKey(ARM_EAST, 270, 180));
                }
                if (vis.hasConnection(Direction.UP)) {
                    keys.add(new PartKey(ARM, 270, 180));
                }
                if (vis.hasConnection(Direction.DOWN)) {
                    keys.add(new PartKey(ARM, 90, 0));
                }
            }
            case EAST -> {
                keys.add(new PartKey(CORE, 90, 270));
                if (vis.terminal()) {
                    keys.add(new PartKey(CAP, 90, 270));
                }
                if (vis.hasConnection(Direction.NORTH)) {
                    keys.add(vis.sideFloorLeft()
                            ? new PartKey(WALL_SIDE_FLOOR_LEFT, 0, 90)
                            : new PartKey(ARM_EAST, 90, 270));
                }
                if (vis.hasConnection(Direction.SOUTH)) {
                    keys.add(vis.sideFloorRight()
                            ? new PartKey(WALL_SIDE_FLOOR_RIGHT, 0, 90)
                            : new PartKey(ARM_EAST, 270, 90));
                }
                if (vis.hasConnection(Direction.WEST)) {
                    keys.add(vis.floorTransition()
                            ? new PartKey(WALL_FLOOR, 0, 90)
                            : new PartKey(UP, 90, 270));
                }
                if (vis.hasConnection(Direction.UP)) {
                    keys.add(new PartKey(ARM, 270, 90));
                }
                if (vis.hasConnection(Direction.DOWN)) {
                    keys.add(new PartKey(ARM, 90, 270));
                }
            }
            case WEST -> {
                keys.add(new PartKey(CORE, 90, 90));
                if (vis.terminal()) {
                    keys.add(new PartKey(CAP, 90, 90));
                }
                if (vis.hasConnection(Direction.NORTH)) {
                    keys.add(vis.sideFloorRight()
                            ? new PartKey(WALL_SIDE_FLOOR_RIGHT, 0, 270)
                            : new PartKey(ARM_EAST, 270, 270));
                }
                if (vis.hasConnection(Direction.SOUTH)) {
                    keys.add(vis.sideFloorLeft()
                            ? new PartKey(WALL_SIDE_FLOOR_LEFT, 0, 270)
                            : new PartKey(ARM_EAST, 90, 90));
                }
                if (vis.hasConnection(Direction.EAST)) {
                    keys.add(vis.floorTransition()
                            ? new PartKey(WALL_FLOOR, 0, 270)
                            : new PartKey(UP, 90, 90));
                }
                if (vis.hasConnection(Direction.UP)) {
                    keys.add(new PartKey(ARM, 270, 270));
                }
                if (vis.hasConnection(Direction.DOWN)) {
                    keys.add(new PartKey(ARM, 90, 90));
                }
            }
            case UP -> {
                keys.add(new PartKey(CORE, 180, 0));
                if (vis.terminal()) {
                    keys.add(new PartKey(CAP, 180, 0));
                }
                if (vis.hasConnection(Direction.NORTH)) {
                    keys.add(new PartKey(ARM, 180, 180));
                }
                if (vis.hasConnection(Direction.SOUTH)) {
                    keys.add(new PartKey(ARM, 180, 0));
                }
                if (vis.hasConnection(Direction.EAST)) {
                    keys.add(new PartKey(ARM, 180, 270));
                }
                if (vis.hasConnection(Direction.WEST)) {
                    keys.add(new PartKey(ARM, 180, 90));
                }
                if (vis.hasConnection(Direction.DOWN)) {
                    keys.add(new PartKey(UP, 180, 0));
                }
            }
            case DOWN -> {
                if (vis.compactCorner()) {
                    int yRot = horizontalYRot(vis.downAlign());
                    if (yRot >= 0) {
                        keys.add(new PartKey(WALL_CORNER, 0, yRot));
                    }
                    break;
                }
                keys.add(new PartKey(CORE, 0, 0));
                if (vis.terminal()) {
                    keys.add(new PartKey(CAP, 0, 0));
                }
                if (vis.hasConnection(Direction.NORTH)) {
                    keys.add(new PartKey(ARM, 0, 0));
                }
                if (vis.hasConnection(Direction.SOUTH)) {
                    keys.add(new PartKey(ARM, 0, 180));
                }
                if (vis.hasConnection(Direction.EAST)) {
                    keys.add(new PartKey(ARM, 0, 90));
                }
                if (vis.hasConnection(Direction.WEST)) {
                    keys.add(new PartKey(ARM, 0, 270));
                }
                if (vis.hasConnection(Direction.UP)) {
                    if (vis.upAlign() == Direction.DOWN) {
                        keys.add(new PartKey(UP, 0, 0));
                    } else {
                        int yRot = horizontalYRot(vis.upAlign());
                        if (yRot >= 0) {
                            keys.add(new PartKey(WALL_UP, 0, yRot));
                        }
                    }
                }
                if (vis.hasConnection(Direction.DOWN) && vis.downAlign() != Direction.DOWN) {
                    int yRot = horizontalYRot(vis.downAlign());
                    if (yRot >= 0) {
                        keys.add(new PartKey(ARM, 0, yRot));
                    }
                }
            }
        }
        return keys;
    }

    private static int horizontalYRot(Direction dir) {
        return switch (dir) {
            case NORTH -> 0;
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> -1;
        };
    }

    private static Set<PartKey> collectRequiredKeys() {
        Set<PartKey> set = new HashSet<>();
        int[] rots = {0, 90, 180, 270};
        for (Direction f : Direction.values()) {
            set.addAll(selectPartKeys(new CopperCableVisualState(f, 0, Direction.DOWN, Direction.DOWN, false, false, false, false, true)));
        }
        for (int y : rots) {
            set.add(new PartKey(ARM, 0, y));
            set.add(new PartKey(ARM, 90, y));
            set.add(new PartKey(ARM, 180, y));
            set.add(new PartKey(ARM, 270, y));
            set.add(new PartKey(ARM_EAST, 90, y));
            set.add(new PartKey(ARM_EAST, 270, y));
            set.add(new PartKey(UP, 90, y));
            set.add(new PartKey(WALL_UP, 0, y));
            set.add(new PartKey(WALL_FLOOR, 0, y));
            set.add(new PartKey(WALL_CORNER, 0, y));
            set.add(new PartKey(WALL_SIDE_FLOOR_LEFT, 0, y));
            set.add(new PartKey(WALL_SIDE_FLOOR_RIGHT, 0, y));
        }
        set.add(new PartKey(UP, 0, 0));
        set.add(new PartKey(UP, 180, 0));
        return Set.copyOf(set);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return useAmbientOcclusion;
    }

    @Override
    public boolean isGui3d() {
        return isGui3d;
    }

    @Override
    public boolean usesBlockLight() {
        return usesBlockLight;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public @NotNull TextureAtlasSprite getParticleIcon() {
        return particleSprite;
    }

    @Override
    public @NotNull ItemOverrides getOverrides() {
        return overrides;
    }
}
