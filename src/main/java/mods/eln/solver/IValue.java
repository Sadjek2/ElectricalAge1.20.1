package mods.eln.solver;

/**
 * Scalar value node in a parsed {@link Equation} expression tree.
 */
@FunctionalInterface
public interface IValue {
    double getValue();
}
