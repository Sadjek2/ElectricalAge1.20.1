package mods.eln.solver;

import java.util.List;

/**
 * Maps a unary prefix operator (e.g. unary {@code -} or {@code !}) to an {@link IOperator}.
 */
public class OperatorMapperA implements IOperatorMapper {
    private final String key;
    private final Class<? extends IOperator> operatorClass;

    public OperatorMapperA(String key, Class<? extends IOperator> operatorClass) {
        this.key = key;
        this.operatorClass = operatorClass;
    }

    @Override
    public IOperator newOperator(String key, int depthDelta, List<Object> args, int argOffset) {
        if (depthDelta != 0 || !this.key.equals(key)) {
            return null;
        }
        if (argOffset - 1 >= 0 && args.get(argOffset - 1) instanceof IValue) {
            return null;
        }
        if (argOffset + 1 >= args.size() || !(args.get(argOffset + 1) instanceof IValue rhs)) {
            return null;
        }

        IOperator operator = IOperatorMapper.instantiate(operatorClass);
        operator.setOperator(new IValue[]{rhs});
        args.set(argOffset, operator);
        args.remove(argOffset + 1);
        return operator;
    }
}
