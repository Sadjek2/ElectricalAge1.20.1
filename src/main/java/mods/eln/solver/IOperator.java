package mods.eln.solver;

/**
 * Operator or function node bound to one or more {@link IValue} operands.
 */
public interface IOperator extends IValue {
    void setOperator(IValue[] values);

    int getRedstoneCost();
}
