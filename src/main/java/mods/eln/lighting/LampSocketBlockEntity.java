package mods.eln.lighting;

import mods.eln.cable.CableRegistries;
import mods.eln.core.ModRegistries;
import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import mods.eln.sim.destruct.IDestructible;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for {@link LampSocketBlock} variants, managing bulb inventory, wired/wireless
 * {@link LampSupplyBlockEntity} power, light emission, bulb aging, and farming crop boost.
 */
public class LampSocketBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider, IDestructible {
    public static final int SLOT_BULB = 0;
    public static final int SLOT_CABLE = 1;
    public static final int INVENTORY_SIZE = 2;

    private static final String TAG_BULB_INV = "ElnBulbInv";
    private static final String TAG_WIRELESS = "ElnWirelessSupply";
    private static final String TAG_CHANNEL = "ElnSupplyChannel";

    private final LampSocketVariant variant;
    private final LampSocketCore core;
    private final ItemStackHandler bulbInventory;
    private final ContainerData containerData;

    private double lifeSyncAccumulator = 0.0;
    private double farmingAccumulator = 0.0;

    public LampSocketBlockEntity(BlockPos pos, BlockState state) {
        super(LightingRegistries.LAMP_SOCKET_BLOCK_ENTITY.get(), pos, state);
        this.variant = state.getBlock() instanceof LampSocketBlock block
                ? block.getVariant()
                : LampSocketVariant.CLASSIC;
        this.core = new LampSocketCore(this.variant);
        this.core.setDestructible(this);
        this.bulbInventory = createBulbInventory(this.variant, this::setChanged);
        this.containerData = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> core.getCurrentLightLevel();
                    case 1 -> core.isPoweredByLampSupply() ? 1 : 0;
                    case 2 -> (int) Math.round(getEffectiveVoltage() * 10.0);
                    case 3 -> (int) Math.round(getBulbLifePercent() * 10.0);
                    case 4 -> hasCable() ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return LampSocketMenu.DATA_COUNT;
            }
        };
    }

    public static boolean isValidCable(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(ModRegistries.COPPER_CABLE_ITEM.get())
                || stack.is(CableRegistries.HV_CABLE_200V_ITEM.get())
                || stack.is(CableRegistries.HV_CABLE_800V_ITEM.get())
                || stack.is(CableRegistries.HV_CABLE_3200V_ITEM.get());
    }

    public static ItemStackHandler createBulbInventory(LampSocketVariant variant, @Nullable Runnable onChanged) {
        return new ItemStackHandler(INVENTORY_SIZE) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                if (slot == SLOT_BULB) {
                    return stack.getItem() instanceof LampBulbItem bulb && variant.accepts(bulb.getSpec());
                }
                if (slot == SLOT_CABLE) {
                    return isValidCable(stack);
                }
                return false;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            protected void onContentsChanged(int slot) {
                if (onChanged != null) {
                    onChanged.run();
                }
            }
        };
    }

    public LampSocketVariant getVariant() {
        return variant;
    }

    public LampSocketCore getCore() {
        return core;
    }

    public ItemStackHandler getBulbInventory() {
        return bulbInventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public double getEffectiveVoltage() {
        if (core.isPoweredByLampSupply() && level != null) {
            LampSupplyBlockEntity supply = LampSupplyBlockEntity.findActiveSupply(level, core.getChannelName());
            return supply != null ? supply.getCore().getVoltage() : 0.0;
        }
        return Math.abs(core.getElectricalLoad().getVoltage());
    }

    public double getBulbLifePercent() {
        ItemStack stack = bulbInventory.getStackInSlot(0);
        if (stack.getItem() instanceof LampBulbItem bulb) {
            double max = bulb.getSpec().getTechnology().getNominalLifeHours();
            return max > 0.0 ? Math.min(100.0, (bulb.getLifeHours(stack) / max) * 100.0) : 0.0;
        }
        return 0.0;
    }

    public boolean hasCable() {
        return isValidCable(bulbInventory.getStackInSlot(SLOT_CABLE));
    }

    public void dropInventory(Level level, BlockPos pos) {
        for (int i = 0; i < bulbInventory.getSlots(); i++) {
            ItemStack stack = bulbInventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                bulbInventory.setStackInSlot(i, ItemStack.EMPTY);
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
        if (state.hasProperty(LampSocketBlock.FACE)) {
            AttachFace face = state.getValue(LampSocketBlock.FACE);
            Direction facing = state.getValue(LampSocketBlock.FACING);
            Direction mountFace = switch (face) {
                case FLOOR -> Direction.DOWN;
                case CEILING -> Direction.UP;
                case WALL -> facing.getOpposite();
            };
            return direction != mountFace && direction != mountFace.getOpposite();
        }
        return direction.getAxis().isHorizontal();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        return canConnectInDirection(direction) ? core.getElectricalLoad() : null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void postSimulatorStep(double dtSeconds) {
        if (level == null || level.isClientSide()) {
            return;
        }
        ItemStack stack = bulbInventory.getStackInSlot(SLOT_BULB);
        LampBulbItem bulbItem = stack.getItem() instanceof LampBulbItem b ? b : null;
        LampBulbSpec spec = bulbItem != null ? bulbItem.getSpec() : null;
        double lifeHours = bulbItem != null ? bulbItem.getLifeHours(stack) : 0.0;
        boolean hasCable = hasCable();

        double wirelessVoltage = 0.0;
        if (spec != null && hasCable && core.isPoweredByLampSupply()) {
            LampSupplyBlockEntity supply = LampSupplyBlockEntity.findActiveSupply(level, core.getChannelName());
            if (supply != null) {
                supply.getCore().addLoadResistance(spec.getResistance());
                wirelessVoltage = supply.getCore().getVoltage();
            }
        }

        LampSocketCore.TickResult res = core.step(
                spec,
                hasCable,
                lifeHours,
                wirelessVoltage,
                dtSeconds,
                level.random.nextDouble()
        );

        if (bulbItem != null && hasCable) {
            if (res.burnedOut()) {
                bulbInventory.setStackInSlot(0, ItemStack.EMPTY);
                setChanged();
            } else {
                lifeSyncAccumulator += dtSeconds;
                if (lifeSyncAccumulator >= 1.0) {
                    lifeSyncAccumulator = 0.0;
                    bulbItem.setLifeHours(stack, res.nextLifeHours());
                    setChanged();
                } else {
                    bulbItem.setLifeHours(stack, res.nextLifeHours());
                }
            }
        }

        BlockState state = getBlockState();
        int light = res.lightLevel();
        boolean lit = light > 0;
        if (state.hasProperty(LampSocketBlock.LIGHT_LEVEL)
                && (state.getValue(LampSocketBlock.LIGHT_LEVEL) != light || state.getValue(LampSocketBlock.LIT) != lit)) {
            level.setBlock(worldPosition,
                    state.setValue(LampSocketBlock.LIGHT_LEVEL, light).setValue(LampSocketBlock.LIT, lit),
                    Block.UPDATE_ALL);
        }

        if (spec != null && spec.getTechnology().getCropGrowthFactor() > 1.0 && lit && level instanceof ServerLevel serverLevel) {
            farmingAccumulator += dtSeconds * spec.getTechnology().getCropGrowthFactor();
            if (farmingAccumulator >= 2.5) {
                farmingAccumulator = 0.0;
                boostNearbyCrops(serverLevel);
            }
        }
    }

    private void boostNearbyCrops(ServerLevel serverLevel) {
        int rx = serverLevel.random.nextInt(7) - 3;
        int ry = serverLevel.random.nextInt(4) - 2;
        int rz = serverLevel.random.nextInt(7) - 3;
        BlockPos target = worldPosition.offset(rx, ry, rz);
        BlockState targetState = serverLevel.getBlockState(target);
        if (targetState.getBlock() instanceof CropBlock crop && !crop.isMaxAge(targetState)) {
            crop.growCrops(serverLevel, target, targetState);
        }
    }

    @Override
    public void destruct() {
        if (level == null || level.isClientSide() || isRemoved()) {
            return;
        }
        level.explode(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                1.2f, Level.ExplosionInteraction.BLOCK);
        level.removeBlock(worldPosition, false);
    }

    @Override
    public String describe() {
        return "LampSocket(" + variant.getId() + ")@" + worldPosition.toShortString();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln." + variant.getId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new LampSocketMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_BULB_INV, bulbInventory.serializeNBT());
        tag.putBoolean(TAG_WIRELESS, core.isPoweredByLampSupply());
        tag.putString(TAG_CHANNEL, core.getChannelName());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_BULB_INV)) {
            bulbInventory.deserializeNBT(tag.getCompound(TAG_BULB_INV));
            if (bulbInventory.getSlots() < INVENTORY_SIZE) {
                ItemStack existingBulb = bulbInventory.getSlots() > 0 ? bulbInventory.getStackInSlot(0) : ItemStack.EMPTY;
                bulbInventory.setSize(INVENTORY_SIZE);
                bulbInventory.setStackInSlot(SLOT_BULB, existingBulb);
            }
        }
        core.setPoweredByLampSupply(tag.getBoolean(TAG_WIRELESS));
        if (tag.contains(TAG_CHANNEL)) {
            core.setChannelName(tag.getString(TAG_CHANNEL));
        }
    }
}
