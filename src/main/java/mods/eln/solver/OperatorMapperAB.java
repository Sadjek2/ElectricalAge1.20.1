package mods.eln.solver;

import java.util.List;

/**
 * Maps a binary infix operator (e.g. {@code +}, {@code -}, {@code *}, {@code /}) to an {@link IOperator}.
 */
public class OperatorMapperAB implements IOperatorMapper {
    private final String key;
    private final Class<? extends IOperator> operatorClass;

    public OperatorMapperAB(String key, Class<? extends IOperator> operatorClass) {
        this.key = key;
        this.operatorClass = operatorClass;
    }

    @Override
    public IOperator newOperator(String key, int depthDelta, List<Object> args, int argOffset) {
        if (depthDelta != 0 || !this.key.equals(key)) {
            return null;
        }
        if (argOffset - 1 < 0 || !(args.get(argOffset - 1) instanceof IValue lhs)) {
            return null;
        }
        if (argOffset + 1 >= args.size() || !(args.get(argOffset + 1) instanceof IValue rhs)) {
            return null;
        }

        IOperator operator = IOperatorMapper.instantiate(operatorClass);
        operator.setOperator(new IValue[]{lhs, rhs});
        args.set(argOffset - 1, operator);
        args.remove(argOffset);
        args.remove(argOffset);
        return operator;
    }
}
