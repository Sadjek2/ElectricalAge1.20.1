package mods.eln.solver;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

/**
 * Matches a token sequence at a given parser position and reduces it into an {@link IOperator}.
 */
public interface IOperatorMapper {
    IOperator newOperator(String key, int depthDelta, List<Object> args, int argOffset);

    /**
     * Instantiates an {@link IOperator} implementation via its no-arg constructor.
     */
    static IOperator instantiate(Class<? extends IOperator> operatorClass) {
        try {
            return operatorClass.getDeclaredConstructor().newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException
                 | NoSuchMethodException | SecurityException e) {
            throw new IllegalStateException("Failed to instantiate operator: " + operatorClass.getName(), e);
        }
    }
}
