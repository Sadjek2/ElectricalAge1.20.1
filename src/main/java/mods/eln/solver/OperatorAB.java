package mods.eln.solver;

/**
 * Base class for binary operators taking two {@link IValue} operands {@code a} and {@code b}.
 */
public abstract class OperatorAB implements IOperator {
    protected IValue a;
    protected IValue b;

    @Override
    public void setOperator(IValue[] values) {
        this.a = values[0];
        this.b = values[1];
    }
}
