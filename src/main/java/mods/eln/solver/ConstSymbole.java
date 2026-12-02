package mods.eln.solver;

/**
 * Named constant symbol in an {@link Equation}.
 */
public class ConstSymbole implements ISymbole {
    private final String name;
    private final double value;

    public ConstSymbole(String name, double value) {
        this.name = name;
        this.value = value;
    }

    @Override
    public double getValue() {
        return value;
    }

    @Override
    public String getName() {
        return name;
    }
}
