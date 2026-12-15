package mods.eln.sensors;

import mods.eln.blocks.SurfaceMountHelper;
import mods.eln.node.IElnElectricalNode;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.ThermalLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Shared {@link BlockEntity} for all 6 sensor variants, bridging their pure-Java cores
 * with {@link mods.eln.node.WorldCircuitManager}, NBT persistence, and {@link SensorMenu}.
 */
public class SensorBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    private static final String TAG_MODE = "SensorMode";
    private static final String TAG_DIR = "DirectionMode";
    private static final String TAG_LOW = "LowValue";
    private static final String TAG_HIGH = "HighValue";
    private static final String TAG_LIGHT = "LightLevel";

    private final SensorVariant variant;
    private final @Nullable ElectricalSensorCore electricalCore;
    private final @Nullable ThermalSensorCore thermalCore;
    private final @Nullable LightSensorCore lightCore;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case SensorMenu.IDX_VARIANT -> variant.ordinal();
                case SensorMenu.IDX_MODE -> getModeOrdinal();
                case SensorMenu.IDX_DIR -> getDirectionOrdinal();
                case SensorMenu.IDX_LOW_LO -> SensorMenu.packLow((float) getLowValue());
                case SensorMenu.IDX_LOW_HI -> SensorMenu.packHigh((float) getLowValue());
                case SensorMenu.IDX_HIGH_LO -> SensorMenu.packLow((float) getHighValue());
                case SensorMenu.IDX_HIGH_HI -> SensorMenu.packHigh((float) getHighValue());
                case SensorMenu.IDX_MEASURED_LO -> SensorMenu.packLow((float) getMeasuredValue());
                case SensorMenu.IDX_MEASURED_HI -> SensorMenu.packHigh((float) getMeasuredValue());
                case SensorMenu.IDX_OUTPUT_V_LO -> SensorMenu.packLow((float) getOutputVoltage());
                case SensorMenu.IDX_OUTPUT_V_HI -> SensorMenu.packHigh((float) getOutputVoltage());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return SensorMenu.DATA_COUNT;
        }
    };

    public SensorBlockEntity(BlockPos pos, BlockState state) {
        this(resolveVariant(state), pos, state);
    }

    private SensorBlockEntity(SensorVariant variant, BlockPos pos, BlockState state) {
        super(SensorRegistries.getBlockEntityType(variant), pos, state);
        this.variant = variant;
        switch (variant.kind()) {
            case ELECTRICAL -> {
                this.electricalCore = new ElectricalSensorCore(variant.isSinglePortOnly());
                this.thermalCore = null;
                this.lightCore = null;
            }
            case THERMAL -> {
                this.electricalCore = null;
                this.thermalCore = new ThermalSensorCore(variant.isSinglePortOnly());
                this.lightCore = null;
            }
            case LIGHT -> {
                this.electricalCore = null;
                this.thermalCore = null;
                this.lightCore = new LightSensorCore(variant.isDayLightOnly());
            }
            default -> throw new IllegalStateException("Unexpected kind: " + variant.kind());
        }
    }

    private static SensorVariant resolveVariant(BlockState state) {
        if (state != null && state.getBlock() instanceof SensorBlock block) {
            return block.getVariant();
        }
        return SensorVariant.VOLTAGE_SENSOR;
    }

    public SensorVariant getVariant() {
        return variant;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    @Override
    public BlockPos getNodePos() {
        return getBlockPos();
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof SensorBlock block) {
            return block.canConnectOnFace(state, level, worldPosition, direction);
        }
        return false;
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (!canConnectInDirection(direction)) {
            return null;
        }
        BlockState state = getBlockState();
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        if (direction == forward) {
            return getOutputLoad();
        }
        if (electricalCore != null) {
            if (electricalCore.isVoltageOnly()) {
                Direction back = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.BACK);
                if (direction == back) {
                    return electricalCore.getALoad();
                }
            } else {
                Direction left = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.LEFT);
                Direction right = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.RIGHT);
                if (direction == left) {
                    return electricalCore.getALoad();
                }
                if (direction == right) {
                    return electricalCore.getBLoad();
                }
            }
        }
        return null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoad() {
        return thermalCore != null ? thermalCore.getThermalLoad() : null;
    }

    @Nullable
    @Override
    public ThermalLoad getThermalLoadForDirection(Direction direction) {
        if (thermalCore == null || !canConnectInDirection(direction)) {
            return null;
        }
        BlockState state = getBlockState();
        Direction forward = SurfaceMountHelper.getPortDirection(state, SurfaceMountHelper.LocalDir.FORWARD);
        return direction == forward ? null : thermalCore.getThermalLoad();
    }

    private ElectricalLoad getOutputLoad() {
        if (electricalCore != null) return electricalCore.getOutputLoad();
        if (thermalCore != null) return thermalCore.getOutputLoad();
        return lightCore.getOutputLoad();
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        if (electricalCore != null) electricalCore.attachToSimulator(simulator);
        if (thermalCore != null) thermalCore.attachToSimulator(simulator);
        if (lightCore != null) lightCore.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        if (electricalCore != null) electricalCore.detachFromSimulator(simulator);
        if (thermalCore != null) thermalCore.detachFromSimulator(simulator);
        if (lightCore != null) lightCore.detachFromSimulator(simulator);
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        if (lightCore != null && level != null && !level.isClientSide() && lightCore.shouldSampleLight(dtSeconds)) {
            lightCore.setLightLevel(sampleWorldLight());
        }
        if (electricalCore != null) electricalCore.preSimulatorStep(dtSeconds);
        if (thermalCore != null) thermalCore.preSimulatorStep(dtSeconds);
        if (lightCore != null) lightCore.preSimulatorStep(dtSeconds);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        if (electricalCore != null) electricalCore.postSimulatorStep(dtSeconds);
        if (thermalCore != null) thermalCore.postSimulatorStep(dtSeconds);
        if (lightCore != null) lightCore.postSimulatorStep(dtSeconds);
    }

    private int sampleWorldLight() {
        if (level == null) {
            return 0;
        }
        int light = 0;
        if (level.dimensionType().hasSkyLight()) {
            int effectiveSky = level.getBrightness(LightLayer.SKY, worldPosition) - level.getSkyDarken();
            float celestialAngle = (float) (level.getTimeOfDay(1.0F) * Math.PI * 2.0);
            light = LightSensorCore.computeDaylightLevel(effectiveSky, celestialAngle);
        }
        if (lightCore != null && !lightCore.isDayLightOnly()) {
            light = Math.max(light, level.getBrightness(LightLayer.BLOCK, worldPosition));
        }
        return light;
    }

    public void applyModeOrdinal(int ordinal) {
        if (electricalCore != null) {
            ElectricalSensorCore.Mode[] values = ElectricalSensorCore.Mode.values();
            if (ordinal >= 0 && ordinal < values.length) {
                electricalCore.setMode(values[ordinal]);
                setChanged();
            }
        } else if (thermalCore != null) {
            ThermalSensorCore.Mode[] values = ThermalSensorCore.Mode.values();
            if (ordinal >= 0 && ordinal < values.length) {
                thermalCore.setMode(values[ordinal]);
                setChanged();
            }
        }
    }

    public void cycleDirectionMode() {
        if (electricalCore != null && !electricalCore.isVoltageOnly()) {
            ElectricalSensorCore.DirectionMode[] values = ElectricalSensorCore.DirectionMode.values();
            int next = (electricalCore.getDirectionMode().ordinal() + 1) % values.length;
            electricalCore.setDirectionMode(values[next]);
            setChanged();
        }
    }

    public void applyRange(double low, double high) {
        if (electricalCore != null) {
            electricalCore.setRange(low, high);
            setChanged();
        } else if (thermalCore != null) {
            thermalCore.setRange(low, high);
            setChanged();
        }
    }

    public int getModeOrdinal() {
        if (electricalCore != null) return electricalCore.getMode().ordinal();
        if (thermalCore != null) return thermalCore.getMode().ordinal();
        return 0;
    }

    public int getDirectionOrdinal() {
        return electricalCore != null ? electricalCore.getDirectionMode().ordinal() : 0;
    }

    public double getLowValue() {
        if (electricalCore != null) return electricalCore.getLowValue();
        if (thermalCore != null) return thermalCore.getLowValue();
        return 0.0;
    }

    public double getHighValue() {
        if (electricalCore != null) return electricalCore.getHighValue();
        if (thermalCore != null) return thermalCore.getHighValue();
        return 15.0;
    }

    public double getMeasuredValue() {
        if (electricalCore != null) return electricalCore.getMeasuredValue();
        if (thermalCore != null) return thermalCore.getMeasuredValue();
        return lightCore != null ? lightCore.getLightLevel() : 0.0;
    }

    public double getOutputVoltage() {
        if (electricalCore != null) return electricalCore.getOutputVoltage();
        if (thermalCore != null) return thermalCore.getOutputVoltage();
        return lightCore != null ? lightCore.getOutputVoltage() : 0.0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (electricalCore != null) {
            tag.putInt(TAG_MODE, electricalCore.getMode().ordinal());
            tag.putInt(TAG_DIR, electricalCore.getDirectionMode().ordinal());
            tag.putDouble(TAG_LOW, electricalCore.getLowValue());
            tag.putDouble(TAG_HIGH, electricalCore.getHighValue());
        } else if (thermalCore != null) {
            tag.putInt(TAG_MODE, thermalCore.getMode().ordinal());
            tag.putDouble(TAG_LOW, thermalCore.getLowValue());
            tag.putDouble(TAG_HIGH, thermalCore.getHighValue());
        } else if (lightCore != null) {
            tag.putInt(TAG_LIGHT, lightCore.getLightLevel());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (electricalCore != null) {
            if (tag.contains(TAG_MODE)) {
                applyModeOrdinal(tag.getInt(TAG_MODE));
            }
            if (tag.contains(TAG_DIR)) {
                int dirOrd = tag.getInt(TAG_DIR);
                ElectricalSensorCore.DirectionMode[] dirs = ElectricalSensorCore.DirectionMode.values();
                if (dirOrd >= 0 && dirOrd < dirs.length) {
                    electricalCore.setDirectionMode(dirs[dirOrd]);
                }
            }
            if (tag.contains(TAG_LOW) && tag.contains(TAG_HIGH)) {
                electricalCore.setRange(tag.getDouble(TAG_LOW), tag.getDouble(TAG_HIGH));
            }
        } else if (thermalCore != null) {
            if (tag.contains(TAG_MODE)) {
                applyModeOrdinal(tag.getInt(TAG_MODE));
            }
            if (tag.contains(TAG_LOW) && tag.contains(TAG_HIGH)) {
                thermalCore.setRange(tag.getDouble(TAG_LOW), tag.getDouble(TAG_HIGH));
            }
        } else if (lightCore != null) {
            if (tag.contains(TAG_LIGHT)) {
                lightCore.setLightLevel(tag.getInt(TAG_LIGHT));
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln." + variant.registryName());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (!variant.hasGui()) {
            return null;
        }
        return new SensorMenu(containerId, playerInventory, this);
    }
}
