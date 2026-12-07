package mods.eln.node;

import mods.eln.blocks.DcGeneratorBlock;
import mods.eln.blocks.LampBlock;
import mods.eln.blocks.SwitchBlock;
import mods.eln.blocks.TestCapacitorBlock;
import mods.eln.blocks.TestTransformerBlock;
import mods.eln.core.ModRegistries;
import mods.eln.menu.DcGeneratorMenu;
import mods.eln.sim.LampPhysics;
import mods.eln.sim.ThermalModel;
import mods.eln.sim.destruct.IDestructible;
import mods.eln.sim.destruct.ThermalWatchdog;
import mods.eln.sim.destruct.VoltageWatchdog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
    private static final String TAG_LAMP_LIFE = "ElnLampLife";
    private static final String TAG_TRANSFORMER_RATIO = "ElnTransformerRatio";
    private static final String TAG_SECONDARY_VOLTAGE = "ElnSecondaryVoltage";

    private double voltage = 0.0;
    private double secondaryVoltage = 0.0;
    private double transformerRatio = 0.25;
    private double observedTerminalVoltage = 0.0;
    private double observedTerminalVoltageB = 0.0;
    private double current = 0.0;
    private double power = 0.0;
    private double temperature = ThermalModel.AMBIENT_TEMP_C;
    private double configuredVoltage = ElnNodeKind.GENERATOR.sourceVoltage;
    private double lampLife = 1.0;
    private ContainerData dcContainerData;
    private ThermalWatchdog thermalWatchdog;
    private VoltageWatchdog voltageWatchdog;
    private VoltageWatchdog voltageWatchdogB;
    private boolean watchdogsInitialized = false;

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
        if (block instanceof TestTransformerBlock) {
            return ElnNodeKind.TEST_TRANSFORMER;
        }
        if (block instanceof TestCapacitorBlock) {
            return ElnNodeKind.TEST_CAPACITOR;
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

    public double getSourceMaxCurrent() {
        return Double.POSITIVE_INFINITY;
    }

    public double getSourceTargetPower() {
        return 0.0;
    }

    public double getSourceMaxVoltage() {
        return getSourceVoltage();
    }

    public double getTransformerRatio() {
        return transformerRatio;
    }

    public double toggleTransformerRatio() {
        this.transformerRatio = this.transformerRatio > 1.0 ? 0.25 : 4.0;
        setChanged();
        return this.transformerRatio;
    }

    public double getSecondaryVoltage() {
        return secondaryVoltage;
    }

    public void setSecondaryVoltage(double secondaryVoltage) {
        this.secondaryVoltage = secondaryVoltage;
    }

    public boolean canConnectInDirection(Direction direction) {
        if (getNodeKind() == ElnNodeKind.SWITCH) {
            return direction == Direction.NORTH || direction == Direction.SOUTH;
        }
        if (getNodeKind() == ElnNodeKind.TEST_TRANSFORMER) {
            BlockState state = getBlockState();
            if (state.hasProperty(TestTransformerBlock.FACING)) {
                Direction facing = state.getValue(TestTransformerBlock.FACING);
                return direction == facing || direction == facing.getOpposite();
            }
        }
        return true;
    }

    public boolean hasThermalLoad() {
        return getNodeKind().hasThermalLoad;
    }

    public double getLampLife() {
        return lampLife;
    }

    public boolean isLampBurnedOut() {
        return getNodeKind() == ElnNodeKind.LAMP && lampLife <= 0.0;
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

    private void ensureWatchdogsInitialized() {
        if (watchdogsInitialized || level == null || level.isClientSide()) {
            return;
        }
        watchdogsInitialized = true;
        ElnNodeKind kind = getNodeKind();
        WorldExplosion explosion = new WorldExplosion(level, worldPosition, kind.name()).cableExplosion();
        IDestructible deferredExplosion = new IDestructible() {
            @Override
            public void destruct() {
                WorldCircuitManager.queueDestruction(explosion);
            }

            @Override
            public String describe() {
                return explosion.describe();
            }
        };

        if (hasThermalLoad() && kind.maxTemperatureC > 0.0) {
            thermalWatchdog = new ThermalWatchdog(this::getTemperature)
                    .setMaximumTemperature(kind.maxTemperatureC);
            thermalWatchdog.setDestroys(deferredExplosion);
        }
        if (kind.hasVoltageWatchdog && kind.nominalVoltage > 0.0) {
            voltageWatchdog = new VoltageWatchdog(() -> observedTerminalVoltage)
                    .setNominalVoltage(kind.nominalVoltage);
            voltageWatchdog.setDestroys(deferredExplosion);
            if (kind == ElnNodeKind.SWITCH) {
                voltageWatchdogB = new VoltageWatchdog(() -> observedTerminalVoltageB)
                        .setNominalVoltage(kind.nominalVoltage);
                voltageWatchdogB.setDestroys(deferredExplosion);
            }
        }
    }

    public void applySimulationResult(double newVoltage, double newCurrent, double newPower, double dtSeconds) {
        applySimulationResult(newVoltage, newCurrent, newPower, 0.0, 0.0, dtSeconds);
    }

    public void applySimulationResult(
            double newVoltage,
            double newCurrent,
            double newPower,
            double neighborConductanceSum,
            double neighborWeightedTempSum,
            double dtSeconds
    ) {
        ElnNodeKind kind = getNodeKind();
        double newTemp;
        if (hasThermalLoad()) {
            double heatingPower = kind == ElnNodeKind.GENERATOR
                    ? newCurrent * newCurrent * kind.sourceInternalResistance
                    : newPower;
            newTemp = ThermalModel.stepWithConduction(
                    this.temperature,
                    heatingPower,
                    kind.coolingFactor,
                    kind.thermalMass,
                    neighborConductanceSum,
                    neighborWeightedTempSum,
                    kind.maxSelfHeatingRateCPerSec,
                    dtSeconds
            );
        } else {
            newTemp = ThermalModel.AMBIENT_TEMP_C;
        }

        boolean changed = Math.abs(this.voltage - newVoltage) > 1e-3
                || Math.abs(this.current - newCurrent) > 1e-3
                || Math.abs(this.power - newPower) > 1e-3
                || Math.abs(this.temperature - newTemp) > 1e-2;

        this.voltage = newVoltage;
        this.observedTerminalVoltage = newVoltage;
        this.observedTerminalVoltageB = newVoltage;
        this.current = newCurrent;
        this.power = newPower;
        this.temperature = newTemp;

        if (level != null && !level.isClientSide()) {
            ensureWatchdogsInitialized();
            if (thermalWatchdog != null && thermalWatchdog.process(dtSeconds)) {
                return;
            }
            if (voltageWatchdog != null && voltageWatchdog.process(dtSeconds)) {
                return;
            }
            if (voltageWatchdogB != null && voltageWatchdogB.process(dtSeconds)) {
                return;
            }
        }

        if (level != null && !level.isClientSide() && kind == ElnNodeKind.LAMP) {
            boolean wasAlive = this.lampLife > 0.0;
            double nextLife = LampPhysics.stepLife(
                    this.lampLife,
                    this.voltage,
                    kind.nominalVoltage,
                    LampPhysics.DEFAULT_NOMINAL_LIFE_SECONDS,
                    dtSeconds
            );
            if (Math.abs(nextLife - this.lampLife) > 1e-6) {
                this.lampLife = nextLife;
                changed = true;
            }
            if (wasAlive && this.lampLife <= 0.0) {
                level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.7f, 1.4f);
            }

            BlockState state = getBlockState();
            int targetLight = isLampBurnedOut()
                    ? 0
                    : LampPhysics.computeLightLevel(this.voltage, kind.nominalVoltage);
            boolean shouldBeLit = targetLight > 0;
            if (state.hasProperty(LampBlock.LIT) && state.hasProperty(LampBlock.LIGHT_LEVEL)) {
                if (state.getValue(LampBlock.LIT) != shouldBeLit
                        || state.getValue(LampBlock.LIGHT_LEVEL) != targetLight) {
                    level.setBlock(
                            worldPosition,
                            state.setValue(LampBlock.LIT, shouldBeLit).setValue(LampBlock.LIGHT_LEVEL, targetLight),
                            Block.UPDATE_ALL
                    );
                }
            }
        }

        if (changed) {
            setChanged();
        }
    }

    /**
     * Updates an open switch with independent voltages on its A (north) and B (south) terminals so
     * {@code voltageWatchdog} and {@code voltageWatchdogB} detect dielectric breakdown independently,
     * matching 1.7.10 {@code ElectricalSwitchElement} ({@code voltageWatchDogA} / {@code voltageWatchDogB}).
     */
    public void applyOpenSwitchTerminalVoltages(double terminalVoltageA, double terminalVoltageB, double dtSeconds) {
        this.voltage = 0.0;
        this.current = 0.0;
        this.power = 0.0;
        this.observedTerminalVoltage = terminalVoltageA;
        this.observedTerminalVoltageB = terminalVoltageB;
        if (level != null && !level.isClientSide()) {
            ensureWatchdogsInitialized();
            if (voltageWatchdog != null && voltageWatchdog.process(dtSeconds)) {
                return;
            }
            if (voltageWatchdogB != null) {
                voltageWatchdogB.process(dtSeconds);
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
        tag.putDouble(TAG_LAMP_LIFE, lampLife);
        tag.putDouble(TAG_TRANSFORMER_RATIO, transformerRatio);
        tag.putDouble(TAG_SECONDARY_VOLTAGE, secondaryVoltage);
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
        if (tag.contains(TAG_LAMP_LIFE)) {
            this.lampLife = Math.max(0.0, Math.min(1.0, tag.getDouble(TAG_LAMP_LIFE)));
        }
        if (tag.contains(TAG_TRANSFORMER_RATIO)) {
            this.transformerRatio = tag.getDouble(TAG_TRANSFORMER_RATIO) > 1.0 ? 4.0 : 0.25;
        }
        if (tag.contains(TAG_SECONDARY_VOLTAGE)) {
            this.secondaryVoltage = tag.getDouble(TAG_SECONDARY_VOLTAGE);
        }
    }
}
