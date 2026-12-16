package mods.eln.solver;

/**
 * Immutable numeric literal node in an {@link Equation}.
 */
public class Constant implements IValue {
    private final double value;

    public Constant(double value) {
        this.value = value;
    }

    @Override
    public double getValue() {
        return value;
    }
}
