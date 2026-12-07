package mods.eln.node;

import mods.eln.blocks.DcGeneratorBlock;
import mods.eln.blocks.LampBlock;
import mods.eln.blocks.SwitchBlock;
import mods.eln.core.ModRegistries;
import mods.eln.menu.DcGeneratorMenu;
import mods.eln.sim.ThermalModel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity representing an electrical node in the Minecraft world.
 * Syncs electrical and thermal state with {@link WorldCircuitManager}.
 */
public class ElnNodeBlockEntity extends BlockEntity implements MenuProvider {
    private static final String TAG_VOLTAGE = "ElnVoltage";
    private static final String TAG_CURRENT = "ElnCurrent";
    private static final String TAG_POWER = "ElnPower";
    private static final String TAG_TEMPERATURE = "ElnTemperature";
    private static final String TAG_CONFIGURED_VOLTAGE = "ElnConfiguredVoltage";

    private static final double LAMP_LIT_THRESHOLD_V = 20.0;

    private double voltage = 0.0;
    private double current = 0.0;
    private double power = 0.0;
    private double temperature = ThermalModel.AMBIENT_TEMP_C;
    private double configuredVoltage = ElnNodeKind.GENERATOR.sourceVoltage;
    private ContainerData dcContainerData;

    public ElnNodeBlockEntity(BlockPos pos, BlockState state) {
        this(ModRegistries.NODE_BLOCK_ENTITY.get(), pos, state);
    }

    protected ElnNodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ElnNodeKind getNodeKind() {
        Block block = getBlockState().getBlock();
        if (block instanceof DcGeneratorBlock) {
            return ElnNodeKind.GENERATOR;
        }
        if (block instanceof SwitchBlock) {
            return ElnNodeKind.SWITCH;
        }
        if (block instanceof LampBlock) {
            return ElnNodeKind.LAMP;
        }
        return ElnNodeKind.CABLE;
    }

    public boolean isConducting() {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof SwitchBlock) {
            return state.getValue(SwitchBlock.CLOSED);
        }
        return true;
    }

    public boolean isSourceActive() {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof DcGeneratorBlock) {
            return state.getValue(DcGeneratorBlock.POWERED);
        }
        return false;
    }

    public double getSourceVoltage() {
        return getNodeKind() == ElnNodeKind.GENERATOR ? configuredVoltage : getNodeKind().sourceVoltage;
    }

    public double getConfiguredVoltage() {
        return configuredVoltage;
    }

    public void setConfiguredVoltage(double configuredVoltage) {
        this.configuredVoltage = Math.max(0.0, Math.min(1000.0, configuredVoltage));
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln.dc_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DcGeneratorMenu(containerId, playerInventory, this);
    }

    public ContainerData getContainerData() {
        if (dcContainerData == null) {
            dcContainerData = new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> (int) Math.round(configuredVoltage * 10.0);
                        case 1 -> isSourceActive() ? 1 : 0;
                        case 2 -> (int) Math.round(getVoltage() * 10.0);
                        case 3 -> (int) Math.round(getCurrent() * 100.0);
                        case 4 -> (int) Math.round(getPower());
                        case 5 -> (int) Math.round(getTemperature() * 10.0);
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {
                }

                @Override
                public int getCount() {
                    return DcGeneratorMenu.DATA_COUNT;
                }
            };
        }
        return dcContainerData;
    }

    public double getSourceInternalResistance() {
        return getNodeKind().sourceInternalResistance;
    }

    public double getVoltage() {
        return voltage;
    }

    public double getCurrent() {
        return current;
    }

    public double getPower() {
        return power;
    }

    public double getTemperature() {
        return temperature;
    }

    public void applySimulationResult(double newVoltage, double newCurrent, double newPower, double dtSeconds) {
        ElnNodeKind kind = getNodeKind();
        double heatingPower = kind == ElnNodeKind.GENERATOR
                ? newCurrent * newCurrent * kind.sourceInternalResistance
                : newPower;
        double newTemp = ThermalModel.step(
                this.temperature,
                heatingPower,
                kind.coolingFactor,
                kind.thermalMass,
                dtSeconds
        );

        boolean changed = Math.abs(this.voltage - newVoltage) > 1e-3
                || Math.abs(this.current - newCurrent) > 1e-3
                || Math.abs(this.power - newPower) > 1e-3
                || Math.abs(this.temperature - newTemp) > 1e-2;

        this.voltage = newVoltage;
        this.current = newCurrent;
        this.power = newPower;
        this.temperature = newTemp;

        if (changed) {
            setChanged();
        }

        if (level != null && !level.isClientSide() && kind == ElnNodeKind.LAMP) {
            BlockState state = getBlockState();
            boolean shouldBeLit = this.voltage >= LAMP_LIT_THRESHOLD_V;
            if (state.hasProperty(LampBlock.LIT) && state.getValue(LampBlock.LIT) != shouldBeLit) {
                level.setBlock(worldPosition, state.setValue(LampBlock.LIT, shouldBeLit), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.register(level, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        super.onChunkUnloaded();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble(TAG_VOLTAGE, voltage);
        tag.putDouble(TAG_CURRENT, current);
        tag.putDouble(TAG_POWER, power);
        tag.putDouble(TAG_TEMPERATURE, temperature);
        tag.putDouble(TAG_CONFIGURED_VOLTAGE, configuredVoltage);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_VOLTAGE)) {
            this.voltage = tag.getDouble(TAG_VOLTAGE);
        }
        if (tag.contains(TAG_CURRENT)) {
            this.current = tag.getDouble(TAG_CURRENT);
        }
        if (tag.contains(TAG_POWER)) {
            this.power = tag.getDouble(TAG_POWER);
        }
        if (tag.contains(TAG_TEMPERATURE)) {
            this.temperature = tag.getDouble(TAG_TEMPERATURE);
        }
        if (tag.contains(TAG_CONFIGURED_VOLTAGE)) {
            this.configuredVoltage = Math.max(0.0, Math.min(1000.0, tag.getDouble(TAG_CONFIGURED_VOLTAGE)));
        }
    }
}
