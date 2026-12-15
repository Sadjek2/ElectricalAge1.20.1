package mods.eln.fluid;

/**
 * Pure-Java 17 core logic for {@link FluidPipeBlockEntity}, managing an internal buffer tank
 * and computing balanced flow rates to adjacent {@code IFluidHandler} neighbors.
 */
public class FluidPipeCore {
    public static final int PIPE_CAPACITY_MB = 1000;
    public static final int MAX_TRANSFER_MB_PER_TICK = 100;

    private final PreciseFluidTank buffer = new PreciseFluidTank(PIPE_CAPACITY_MB);

    public PreciseFluidTank getBuffer() {
        return buffer;
    }

    /**
     * Computes how many mB to push to a neighbor tank with {@code neighborAmountMb}/{@code neighborCapacityMb}
     * to equalize fill levels, bounded by {@link #MAX_TRANSFER_MB_PER_TICK}.
     */
    public int computeEqualizePushMb(int neighborAmountMb, int neighborCapacityMb, boolean isNeighborPipe) {
        int myAmount = buffer.getAmountMb();
        if (myAmount <= 0 || neighborCapacityMb <= 0 || neighborAmountMb >= neighborCapacityMb) {
            return 0;
        }
        int space = neighborCapacityMb - neighborAmountMb;
        int desired;
        if (isNeighborPipe) {
            int diff = myAmount - neighborAmountMb;
            if (diff <= 1) {
                return 0;
            }
            desired = diff / 2;
        } else {
            desired = myAmount;
        }
        return Math.min(MAX_TRANSFER_MB_PER_TICK, Math.min(space, desired));
    }
}
