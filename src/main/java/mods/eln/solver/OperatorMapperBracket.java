package mods.eln.solver;

import java.util.List;

/**
 * Reduces a parenthesized single value {@code ( expr )} into an {@link Equation.Bracket} node.
 */
public class OperatorMapperBracket implements IOperatorMapper {
    @Override
    public IOperator newOperator(String key, int depthDelta, List<Object> args, int argOffset) {
        if (depthDelta != -1 || !"(".equals(key)) {
            return null;
        }
        if (argOffset > args.size() - 3) {
            return null;
        }
        if (args.get(argOffset + 1) instanceof IValue inner && ")".equals(args.get(argOffset + 2))) {
            IOperator operator = new Equation.Bracket();
            operator.setOperator(new IValue[]{inner});
            args.set(argOffset, operator);
            args.remove(argOffset + 1);
            args.remove(argOffset + 1);
            return operator;
        }
        return null;
    }
}
