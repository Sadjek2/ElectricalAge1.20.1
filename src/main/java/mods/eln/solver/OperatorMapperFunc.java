package mods.eln.solver;

import java.util.List;

/**
 * Maps a function call {@code name(arg1, ..., argN)} to an {@link IOperator}.
 */
public class OperatorMapperFunc implements IOperatorMapper {
    private final String key;
    private final int argCount;
    private final Class<? extends IOperator> operatorClass;

    public OperatorMapperFunc(String key, int argCount, Class<? extends IOperator> operatorClass) {
        this.key = key;
        this.argCount = argCount;
        this.operatorClass = operatorClass;
    }

    @Override
    public IOperator newOperator(String key, int depthDelta, List<Object> args, int argOffset) {
        if (depthDelta != -1 || !this.key.equals(key) || !isFuncReady(args, argOffset)) {
            return null;
        }

        IOperator operator = IOperatorMapper.instantiate(operatorClass);
        IValue[] operatorArgs = new IValue[argCount];
        for (int i = 0; i < argCount; i++) {
            operatorArgs[i] = (IValue) args.get(argOffset + 2 * (i + 1));
        }
        operator.setOperator(operatorArgs);
        args.set(argOffset, operator);
        removeFuncTokens(args, argOffset);
        return operator;
    }

    private boolean isFuncReady(List<Object> list, int argOffset) {
        int pos = argOffset + 1;
        int end = pos + 2 + argCount * 2 - 1;
        int counter = 0;

        while (pos < end) {
            if (pos >= list.size()) {
                return false;
            }
            Object token = list.get(pos);
            if (counter == 0) {
                if (!"(".equals(token)) return false;
            } else if (pos == end - 1) {
                if (!")".equals(token)) return false;
            } else if ((counter % 2) == 1) {
                if (!(token instanceof IValue)) return false;
            } else {
                if (!",".equals(token)) return false;
            }
            counter++;
            pos++;
        }
        return true;
    }

    private void removeFuncTokens(List<Object> list, int offset) {
        int count = 2 + argCount * 2 - 1;
        for (int idx = 0; idx < count; idx++) {
            list.remove(offset + 1);
        }
    }
}
