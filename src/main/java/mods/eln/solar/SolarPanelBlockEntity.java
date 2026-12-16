package mods.eln.solar;

import mods.eln.node.IElnElectricalNode;
import mods.eln.node.WorldCircuitManager;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.Simulator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * BlockEntity for all 4 Solar Panel variants.
 * Integrates {@link SolarPanelCore} with {@link WorldCircuitManager}'s {@link Simulator},
 * computes sky/weather/angle irradiance, manages the Solar Tracker slot, and syncs
 * tilt angle + telemetry to the client GUI and {@link SolarPanelBlockEntityRenderer}.
 */
public class SolarPanelBlockEntity extends BlockEntity implements IElnElectricalNode, MenuProvider {
    public static final int SLOT_TRACKER = 0;
    public static final int SLOT_COUNT = 1;

    private static final String TAG_INV = "ElnSolarInv";
    private static final String TAG_PANEL_ALPHA = "ElnPanelAlpha";
    private static final String TAG_POS_VOLTAGE = "ElnPosVoltage";
    private static final String TAG_NEG_VOLTAGE = "ElnNegVoltage";

    private final SolarPanelTier tier;
    private final SolarPanelCore core;
    private final ItemStackHandler inventory = createInventory();
    private final LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> inventory);
    private final ContainerData containerData = createContainerData();

    private double lastSyncedAlpha = Double.NaN;
    private boolean lastSyncedTracker = false;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SolarRegistries.SOLAR_PANEL_BLOCK_ENTITY.get(), pos, state);
        this.tier = (state.getBlock() instanceof SolarPanelBlock block)
                ? block.getTier()
                : SolarPanelTier.SMALL;
        this.core = new SolarPanelCore(this.tier);
    }

    private ItemStackHandler createInventory() {
        return new ItemStackHandler(SLOT_COUNT) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return slot == SLOT_TRACKER && stack.getItem() instanceof SolarTrackerItem;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            protected void onContentsChanged(int slot) {
                syncTrackerState();
                setChanged();
                syncToClient();
            }
        };
    }

    public static ItemStackHandler createClientInventory() {
        return new ItemStackHandler(SLOT_COUNT) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return slot == SLOT_TRACKER && stack.getItem() instanceof SolarTrackerItem;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        };
    }

    private ContainerData createContainerData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> (int) Math.round(Math.toDegrees(core.getPanelAlpha()) * 10.0);
                    case 1 -> (int) Math.round(Math.toDegrees(core.getLastSolarAlpha()) * 10.0);
                    case 2 -> (int) Math.round(core.getPower() * 10.0);
                    case 3 -> (int) Math.round(core.getVoltage() * 100.0);
                    case 4 -> (int) Math.round(core.getCurrent() * 100.0);
                    case 5 -> core.hasTracker() ? 1 : 0;
                    case 6 -> (int) Math.round(core.getLastSolarLight() * 100.0);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Server-authoritative telemetry
            }

            @Override
            public int getCount() {
                return SolarPanelMenu.DATA_COUNT;
            }
        };
    }

    private void syncTrackerState() {
        core.setHasTracker(!inventory.getStackInSlot(SLOT_TRACKER).isEmpty());
    }

    public boolean tryInsertTracker(ItemStack held, boolean creative) {
        if (!tier.canRotate || !inventory.getStackInSlot(SLOT_TRACKER).isEmpty()) {
            return false;
        }
        ItemStack single = held.copyWithCount(1);
        inventory.setStackInSlot(SLOT_TRACKER, single);
        if (!creative) {
            held.shrink(1);
        }
        return true;
    }

    public void setPanelAlphaFromClient(double alphaRadians) {
        if (!tier.canRotate || core.hasTracker()) {
            return;
        }
        core.setPanelAlpha(alphaRadians);
        setChanged();
        syncToClient();
    }

    public void sendMultimeterReading(Player player) {
        String voltage = String.format(Locale.ROOT, "%.1f", core.getVoltage());
        String current = String.format(Locale.ROOT, "%.2f", core.getCurrent());
        String power = String.format(Locale.ROOT, "%.1f", core.getPower());
        String efficiency = String.format(Locale.ROOT, "%.0f%%", core.getLastSolarLight() * 100.0);
        player.displayClientMessage(
                Component.literal(String.format(
                        Locale.ROOT,
                        "Solar Panel: %s V | %s A | %s W (%s)",
                        voltage, current, power, efficiency
                )),
                true
        );
    }

    public void dropContents() {
        if (level == null) {
            return;
        }
        SimpleContainer container = new SimpleContainer(inventory.getSlots());
        for (int i = 0; i < inventory.getSlots(); i++) {
            container.setItem(i, inventory.getStackInSlot(i));
        }
        Containers.dropContents(level, worldPosition, container);
    }

    public SolarPanelTier getTier() {
        return tier;
    }

    public SolarPanelCore getCore() {
        return core;
    }

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getContainerData() {
        return containerData;
    }

    public double getPanelAlphaForRender() {
        return core.getPanelAlpha();
    }

    public boolean hasTrackerForRender() {
        return core.hasTracker();
    }

    public ElectricalLoad getNegativeLoad() {
        return core.getNegativeLoad();
    }

    @Override
    public BlockPos getNodePos() {
        return worldPosition;
    }

    @Override
    public boolean isNodeRemoved() {
        return isRemoved();
    }

    @Override
    public boolean canConnectInDirection(Direction direction) {
        if (!direction.getAxis().isHorizontal()) {
            return false;
        }
        Direction facing = getBlockState().getValue(SolarPanelBlock.FACING);
        if (tier.multiblock) {
            return direction == facing;
        }
        return direction == facing.getCounterClockWise() || direction == facing.getClockWise();
    }

    @Nullable
    @Override
    public ElectricalLoad getElectricalLoadForDirection(Direction direction) {
        if (!direction.getAxis().isHorizontal()) {
            return null;
        }
        Direction facing = getBlockState().getValue(SolarPanelBlock.FACING);
        if (tier.multiblock) {
            return direction == facing ? core.getPositiveLoad() : null;
        }
        if (direction == facing.getCounterClockWise()) {
            return core.getPositiveLoad();
        }
        if (direction == facing.getClockWise()) {
            return core.getNegativeLoad();
        }
        return null;
    }

    @Override
    public void attachToSimulator(Simulator simulator) {
        syncTrackerState();
        core.attachToSimulator(simulator);
    }

    @Override
    public void detachFromSimulator(Simulator simulator) {
        core.detachFromSimulator(simulator);
    }

    @Override
    public void preSimulatorStep(double dtSeconds) {
        if (level == null || level.isClientSide()) {
            return;
        }
        if (!core.stepTimer(dtSeconds, level.random.nextDouble())) {
            return;
        }

        double solarAlpha = SolarPanelCore.computeSolarAlpha(level.getSunAngle(0.0f));
        double skyTransmission = computeSkyTransmission(level, solarAlpha);
        core.updateSolar(solarAlpha, level.isRaining(), level.isThundering(), skyTransmission);

        if (Double.isNaN(lastSyncedAlpha)
                || Math.abs(core.getPanelAlpha() - lastSyncedAlpha) > 1.0e-3
                || core.hasTracker() != lastSyncedTracker) {
            syncToClient();
        }
    }

    private double computeSkyTransmission(Level lvl, double solarAlpha) {
        if (solarAlpha < 0.0 || solarAlpha >= Math.PI) {
            return 0.0;
        }
        if (!lvl.dimensionType().hasSkyLight()) {
            return 0.0;
        }

        double x = worldPosition.getX() + 0.5 + tier.solarOffsetX;
        double y = worldPosition.getY() + 0.5 + tier.solarOffsetY;
        double z = worldPosition.getZ() + 0.5 + tier.solarOffsetZ;

        double xD = Math.cos(solarAlpha);
        double yD = Math.sin(solarAlpha);
        if (Math.abs(xD) > yD) {
            double absX = Math.abs(xD);
            xD = Math.signum(xD);
            yD /= absX;
        } else {
            xD /= yD;
            yD = 1.0;
        }

        double transmission = 1.0;
        int maxY = lvl.getMaxBuildHeight();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (y < maxY) {
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(z);
            cursor.set(bx, by, bz);
            if (!lvl.isLoaded(cursor)) {
                break;
            }
            int opacity = lvl.getBlockState(cursor).getLightBlock(lvl, cursor);
            if (opacity >= 15) {
                return 0.0;
            }
            if (opacity > 0) {
                transmission *= (15.0 - opacity) / 15.0;
            }
            x += xD;
            y += yD;
        }
        return transmission;
    }

    private void syncToClient() {
        if (level != null && !level.isClientSide()) {
            lastSyncedAlpha = core.getPanelAlpha();
            lastSyncedTracker = core.hasTracker();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return tier.multiblock ? new AABB(worldPosition).inflate(3.0, 2.0, 3.0) : super.getRenderBoundingBox();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.register(level, this);
            if (tier.multiblock) {
                Direction facing = getBlockState().getValue(SolarPanelBlock.FACING);
                BlockPos groundPos = SolarPanelBlock.getGroundPortPos(worldPosition, facing);
                if (level.getBlockEntity(groundPos) instanceof SolarPanelGhostBlockEntity ghost) {
                    WorldCircuitManager.refreshConnections(level, ghost);
                }
            }
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            WorldCircuitManager.unregister(level, this);
        }
        itemHandler.invalidate();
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
        tag.put(TAG_INV, inventory.serializeNBT());
        tag.putDouble(TAG_PANEL_ALPHA, core.getPanelAlpha());
        tag.putDouble(TAG_POS_VOLTAGE, core.getPositiveLoad().getVoltage());
        tag.putDouble(TAG_NEG_VOLTAGE, core.getNegativeLoad().getVoltage());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INV)) {
            inventory.deserializeNBT(tag.getCompound(TAG_INV));
        }
        if (tag.contains(TAG_PANEL_ALPHA)) {
            core.setPanelAlpha(tag.getDouble(TAG_PANEL_ALPHA));
        }
        if (tag.contains(TAG_POS_VOLTAGE)) {
            core.getPositiveLoad().setVoltage(tag.getDouble(TAG_POS_VOLTAGE));
        }
        if (tag.contains(TAG_NEG_VOLTAGE)) {
            core.getNegativeLoad().setVoltage(tag.getDouble(TAG_NEG_VOLTAGE));
        }
        syncTrackerState();
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putDouble(TAG_PANEL_ALPHA, core.getPanelAlpha());
        tag.putBoolean("ElnHasTracker", core.hasTracker());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        if (tag.contains(TAG_PANEL_ALPHA)) {
            core.setPanelAlpha(tag.getDouble(TAG_PANEL_ALPHA));
        }
        if (tag.contains("ElnHasTracker")) {
            core.setHasTracker(tag.getBoolean("ElnHasTracker"));
        }
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.eln." + tier.registryName);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SolarPanelMenu(containerId, playerInventory, this);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && tier.canRotate) {
            return itemHandler.cast();
        }
        return super.getCapability(cap, side);
    }
}
