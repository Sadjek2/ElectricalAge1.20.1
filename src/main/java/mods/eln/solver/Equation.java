package mods.eln.solver;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/**
 * Pure-Java mathematical and control-logic expression parser and evaluator.
 * <p>
 * Ported from {@code mods.eln.solver.Equation} (1.7.10) without any Minecraft dependencies.
 */
public class Equation implements IValue, ISolverState {
    public static final String STATIC_SEPARATOR_LIST = "+-*&|/^,()<>=!";
    public static final Map<Integer, List<IOperatorMapper>> STATIC_OPERATOR_LIST = new HashMap<>();

    static {
        int priority = 0;

        List<IOperatorMapper> p0 = new ArrayList<>();
        p0.add(new OperatorMapperFunc("min", 2, Min.class));
        p0.add(new OperatorMapperFunc("max", 2, Max.class));
        p0.add(new OperatorMapperFunc("sin", 1, Sin.class));
        p0.add(new OperatorMapperFunc("cos", 1, Cos.class));
        p0.add(new OperatorMapperFunc("asin", 1, Asin.class));
        p0.add(new OperatorMapperFunc("acos", 1, Acos.class));
        p0.add(new OperatorMapperFunc("abs", 1, Abs.class));
        p0.add(new OperatorMapperFunc("ramp", 1, Ramp.class));
        p0.add(new OperatorMapperFunc("integrate", 2, Integrator.class));
        p0.add(new OperatorMapperFunc("integrate", 3, IntegratorMinMax.class));
        p0.add(new OperatorMapperFunc("derivate", 1, Derivator.class));
        p0.add(new OperatorMapperFunc("pow", 2, Pow.class));
        p0.add(new OperatorMapperFunc("pid", 5, Pid.class));
        p0.add(new OperatorMapperFunc("pid", 7, PidMinMax.class));
        p0.add(new OperatorMapperFunc("batteryCharge", 1, BatteryCharge.class));
        p0.add(new OperatorMapperFunc("rs", 2, Rs.class));
        p0.add(new OperatorMapperFunc("rc", 2, RC.class));
        p0.add(new OperatorMapperFunc("if", 3, If.class));
        p0.add(new OperatorMapperFunc("scale", 5, Scale.class));
        p0.add(new OperatorMapperFunc("mod", 2, Mod.class));
        p0.add(new OperatorMapperBracket());
        STATIC_OPERATOR_LIST.put(priority++, p0);

        STATIC_OPERATOR_LIST.put(priority++, new ArrayList<>());

        List<IOperatorMapper> p2 = new ArrayList<>();
        p2.add(new OperatorMapperA("-", Inv.class));
        p2.add(new OperatorMapperA("!", Not.class));
        p2.add(new OperatorMapperAB("*", Mul.class));
        p2.add(new OperatorMapperAB("/", Div.class));
        STATIC_OPERATOR_LIST.put(priority++, p2);

        List<IOperatorMapper> p3 = new ArrayList<>();
        p3.add(new OperatorMapperAB("+", Add.class));
        p3.add(new OperatorMapperAB("-", Sub.class));
        STATIC_OPERATOR_LIST.put(priority++, p3);

        List<IOperatorMapper> p4 = new ArrayList<>();
        p4.add(new OperatorMapperAB(">", Bigger.class));
        p4.add(new OperatorMapperAB("<", Smaller.class));
        STATIC_OPERATOR_LIST.put(priority++, p4);

        List<IOperatorMapper> p5 = new ArrayList<>();
        p5.add(new OperatorMapperAB("=", Eguals.class));
        p5.add(new OperatorMapperAB("^", NotEguals.class));
        p5.add(new OperatorMapperAB("&", And.class));
        p5.add(new OperatorMapperAB("|", Or.class));
        STATIC_OPERATOR_LIST.put(priority, p5);
    }

    private final LinkedList<String> stringList = new LinkedList<>();
    private final List<ISolverState> stateList = new ArrayList<>();
    private final Map<Integer, List<IOperatorMapper>> operatorList = new HashMap<>();
    private final List<ISymbole> symbolList = new ArrayList<>();
    private final List<ISolverProcess> processList = new ArrayList<>();

    private String separatorList = "";
    private int iterationLimit = 100;
    private IValue root;
    private int operatorCount;

    public void setUpDefaultOperatorAndMapper() {
        for (Map.Entry<Integer, List<IOperatorMapper>> entry : STATIC_OPERATOR_LIST.entrySet()) {
            operatorList.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        separatorList += STATIC_SEPARATOR_LIST;
    }

    public void addMapper(int priority, IOperatorMapper mapper) {
        operatorList.computeIfAbsent(priority, k -> new ArrayList<>()).add(mapper);
    }

    public void addSymbol(Collection<? extends ISymbole> symbols) {
        if (symbols != null) {
            this.symbolList.addAll(symbols);
        }
    }

    public void addSymbol(ISymbole symbol) {
        if (symbol != null) {
            this.symbolList.add(symbol);
        }
    }

    public int getIterationLimit() {
        return iterationLimit;
    }

    public void setIterationLimit(int iterationLimit) {
        this.iterationLimit = iterationLimit;
    }

    public int getOperatorCount() {
        return operatorCount;
    }

    public IValue getRoot() {
        return root;
    }

    public boolean isValid() {
        return root != null;
    }

    public boolean isSymboleUsed(ISymbole symbole) {
        if (!isValid() || symbole == null) {
            return false;
        }
        return stringList.contains(symbole.getName());
    }

    public void preProcess(String expression) {
        stringList.clear();
        stateList.clear();
        processList.clear();
        operatorCount = 0;
        root = null;

        if (expression == null) {
            return;
        }

        String exp = expression.replace(" ", "");
        LinkedList<Object> tokens = tokenize(exp);
        resolveLiteralsAndSymbols(tokens);
        reduceTokens(tokens);

        if (tokens.size() == 1 && tokens.get(0) instanceof IValue value) {
            root = value;
        }
    }

    private LinkedList<Object> tokenize(String exp) {
        LinkedList<Object> tokens = new LinkedList<>();
        StringBuilder stack = new StringBuilder();

        for (int idx = 0; idx < exp.length(); idx++) {
            char c = exp.charAt(idx);
            if (separatorList.indexOf(c) >= 0) {
                if (!stack.isEmpty()) {
                    String token = stack.toString();
                    tokens.add(token);
                    stringList.add(token);
                    stack.setLength(0);
                }
                tokens.add(String.valueOf(c));
            } else {
                stack.append(c);
            }
        }
        if (!stack.isEmpty()) {
            String token = stack.toString();
            tokens.add(token);
            stringList.add(token);
        }
        return tokens;
    }

    private void resolveLiteralsAndSymbols(LinkedList<Object> tokens) {
        for (int idx = 0; idx < tokens.size(); idx++) {
            Object obj = tokens.get(idx);
            if (!(obj instanceof String str)) {
                continue;
            }
            IValue resolved = findSymbol(str);
            if (resolved == null) {
                resolved = parseNumberOrConstant(str);
            }
            if (resolved != null) {
                tokens.set(idx, resolved);
            }
        }
    }

    private IValue findSymbol(String name) {
        for (ISymbole symbol : symbolList) {
            if (Objects.equals(symbol.getName(), name)) {
                return symbol;
            }
        }
        return null;
    }

    private static IValue parseNumberOrConstant(String str) {
        if ("PI".equals(str) || "pi".equals(str)) {
            return new Constant(Math.PI);
        }
        try {
            return new Constant(Double.parseDouble(str));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void reduceTokens(LinkedList<Object> tokens) {
        int depthMax = getDepthMax(tokens);
        int priority = -1;
        int remainingIterations = iterationLimit;

        while (tokens.size() > 1 && remainingIterations != 0) {
            remainingIterations--;
            priority++;
            int depth = 0;

            for (int idx = 0; idx < tokens.size(); idx++) {
                Object obj = tokens.get(idx);
                if (!(obj instanceof String str)) {
                    continue;
                }

                List<IOperatorMapper> mappers = operatorList.get(priority);
                if (mappers != null) {
                    int depthDelta = depth - depthMax;
                    IOperator matched = tryMapOperator(mappers, str, depthDelta, tokens, idx);
                    if (matched != null) {
                        if (matched instanceof ISolverProcess process) {
                            processList.add(process);
                        }
                        if (matched instanceof ISolverState state) {
                            stateList.add(state);
                        }
                        operatorCount += matched.getRedstoneCost();
                        depthMax = getDepthMax(tokens);
                        priority = -1;
                        break;
                    }
                }

                if ("(".equals(str)) {
                    depth++;
                } else if (")".equals(str)) {
                    depth--;
                }
            }
        }
    }

    private static IOperator tryMapOperator(
            List<IOperatorMapper> mappers,
            String token,
            int depthDelta,
            List<Object> tokens,
            int idx
    ) {
        for (IOperatorMapper mapper : mappers) {
            IOperator operator = mapper.newOperator(token, depthDelta, tokens, idx);
            if (operator != null) {
                return operator;
            }
        }
        return null;
    }

    public int getDepthMax(List<Object> list) {
        int depthMax = 0;
        int depth = 0;
        for (Object obj : list) {
            if (obj instanceof String str) {
                if ("(".equals(str)) {
                    depth++;
                } else if (")".equals(str)) {
                    depth--;
                }
                if (depth > depthMax) {
                    depthMax = depth;
                }
            }
        }
        return depthMax;
    }

    @Override
    public double getValue() {
        return root == null ? 0.0 : root.getValue();
    }

    public double getValue(double deltaT) {
        if (root == null) {
            return 0.0;
        }
        for (ISolverProcess process : processList) {
            process.process(deltaT);
        }
        return root.getValue();
    }

    @Override
    public void readState(StateStore store, String prefix) {
        if (!isValid()) {
            return;
        }
        int idx = 0;
        for (ISolverState state : stateList) {
            state.readState(store, prefix + idx);
            idx++;
        }
    }

    @Override
    public void writeState(StateStore store, String prefix) {
        if (!isValid()) {
            return;
        }
        int idx = 0;
        for (ISolverState state : stateList) {
            state.writeState(store, prefix + idx);
            idx++;
        }
    }

    /**
     * Shared base class for single-operand operators.
     */
    public abstract static class OperatorA implements IOperator {
        protected IValue a;

        @Override
        public void setOperator(IValue[] values) {
            this.a = values[0];
        }
    }

    /** Logical equality on thresholded signals ({@code > 0.5}). */
    public static class Eguals extends OperatorAB {
        @Override
        public double getValue() {
            return (a.getValue() > 0.5) == (b.getValue() > 0.5) ? 1.0 : 0.0;
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    /** Logical inequality on thresholded signals ({@code > 0.5}). */
    public static class NotEguals extends OperatorAB {
        @Override
        public double getValue() {
            return (a.getValue() > 0.5) != (b.getValue() > 0.5) ? 1.0 : 0.0;
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Bigger extends OperatorAB {
        @Override
        public double getValue() {
            return a.getValue() > b.getValue() ? 1.0 : 0.0;
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Smaller extends OperatorAB {
        @Override
        public double getValue() {
            return a.getValue() < b.getValue() ? 1.0 : 0.0;
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class And extends OperatorAB {
        @Override
        public double getValue() {
            return (a.getValue() > 0.5 && b.getValue() > 0.5) ? 1.0 : 0.0;
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Or extends OperatorAB {
        @Override
        public double getValue() {
            return (a.getValue() > 0.5 || b.getValue() > 0.5) ? 1.0 : 0.0;
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Add extends OperatorAB {
        @Override
        public double getValue() {
            return a.getValue() + b.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Sub extends OperatorAB {
        @Override
        public double getValue() {
            return a.getValue() - b.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Mul extends OperatorAB {
        @Override
        public double getValue() {
            return a.getValue() * b.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Div extends OperatorAB {
        @Override
        public double getValue() {
            return a.getValue() / b.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Mod extends OperatorAB {
        @Override
        public double getValue() {
            return a.getValue() % b.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Inv extends OperatorA {
        @Override
        public double getValue() {
            return -a.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Not extends OperatorA {
        @Override
        public double getValue() {
            return 1.0 - a.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Bracket extends OperatorA {
        @Override
        public double getValue() {
            return a.getValue();
        }

        @Override
        public int getRedstoneCost() {
            return 0;
        }
    }

    public static class Abs extends OperatorA {
        @Override
        public double getValue() {
            return Math.abs(a.getValue());
        }

        @Override
        public int getRedstoneCost() {
            return 1;
        }
    }

    public static class Sin extends OperatorA {
        @Override
        public double getValue() {
            return Math.sin(a.getValue());
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    public static class Cos extends OperatorA {
        @Override
        public double getValue() {
            return Math.cos(a.getValue());
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    public static class Asin extends OperatorA {
        @Override
        public double getValue() {
            return Math.asin(a.getValue());
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    public static class Acos extends OperatorA {
        @Override
        public double getValue() {
            return Math.acos(a.getValue());
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    public static class Pow extends OperatorAB {
        @Override
        public double getValue() {
            return Math.pow(a.getValue(), b.getValue());
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    public static class Ramp implements IOperator, ISolverState, ISolverProcess {
        private double counter;
        private IValue period;

        @Override
        public double getValue() {
            return counter;
        }

        @Override
        public void readState(StateStore store, String prefix) {
            counter = store.getDouble(prefix + "counter");
        }

        @Override
        public void writeState(StateStore store, String prefix) {
            store.putDouble(prefix + "counter", counter);
        }

        @Override
        public void process(double time) {
            double p = period.getValue();
            counter += time / p;
            if (counter >= 1.0) {
                counter -= 1.0;
            }
            if (counter >= 1.0) {
                counter = 0.0;
            }
        }

        @Override
        public void setOperator(IValue[] values) {
            this.period = values[0];
        }

        @Override
        public int getRedstoneCost() {
            return 3;
        }
    }

    public static class Integrator implements IOperator, ISolverState, ISolverProcess {
        private double counter;
        private IValue probe;
        private IValue reset;

        @Override
        public double getValue() {
            return counter;
        }

        @Override
        public void readState(StateStore store, String prefix) {
            counter = store.getDouble(prefix + "counter");
        }

        @Override
        public void writeState(StateStore store, String prefix) {
            store.putDouble(prefix + "counter", counter);
        }

        @Override
        public void process(double time) {
            counter += time * probe.getValue();
            if (reset.getValue() > 0.5) {
                counter = 0.0;
            }
        }

        @Override
        public void setOperator(IValue[] values) {
            this.probe = values[0];
            this.reset = values[1];
        }

        @Override
        public int getRedstoneCost() {
            return 4;
        }
    }

    public static class IntegratorMinMax implements IOperator, ISolverState, ISolverProcess {
        private double counter;
        private IValue probe;
        private IValue min;
        private IValue max;

        @Override
        public double getValue() {
            return counter;
        }

        @Override
        public void readState(StateStore store, String prefix) {
            counter = store.getDouble(prefix + "counter");
        }

        @Override
        public void writeState(StateStore store, String prefix) {
            store.putDouble(prefix + "counter", counter);
        }

        @Override
        public void process(double time) {
            counter += time * probe.getValue();
            double minVal = min.getValue();
            double maxVal = max.getValue();
            if (counter < minVal) {
                counter = minVal;
            }
            if (counter > maxVal) {
                counter = maxVal;
            }
        }

        @Override
        public void setOperator(IValue[] values) {
            this.probe = values[0];
            this.min = values[1];
            this.max = values[2];
        }

        @Override
        public int getRedstoneCost() {
            return 4;
        }
    }

    public static class Derivator implements IOperator, ISolverState, ISolverProcess {
        private double old;
        private double lastValue;
        private IValue probe;

        @Override
        public double getValue() {
            return lastValue;
        }

        @Override
        public void readState(StateStore store, String prefix) {
            old = store.getDouble(prefix + "old");
            lastValue = store.getDouble(prefix + "value");
        }

        @Override
        public void writeState(StateStore store, String prefix) {
            store.putDouble(prefix + "old", old);
            store.putDouble(prefix + "value", lastValue);
        }

        @Override
        public void process(double time) {
            double next = probe.getValue();
            lastValue = (next - old) / time;
            old = next;
        }

        @Override
        public void setOperator(IValue[] values) {
            this.probe = values[0];
        }

        @Override
        public int getRedstoneCost() {
            return 3;
        }
    }

    public static class Pid implements IOperator, ISolverState, ISolverProcess {
        private double iStack;
        private double oldError;
        private double dValue;

        private IValue target;
        private IValue hit;
        private IValue p;
        private IValue i;
        private IValue d;

        @Override
        public double getValue() {
            return oldError * p.getValue() + iStack + dValue * d.getValue();
        }

        @Override
        public void readState(StateStore store, String prefix) {
            iStack = store.getDouble(prefix + "iStack");
            oldError = store.getDouble(prefix + "oldError");
            dValue = store.getDouble(prefix + "dValue");
        }

        @Override
        public void writeState(StateStore store, String prefix) {
            store.putDouble(prefix + "iStack", iStack);
            store.putDouble(prefix + "oldError", oldError);
            store.putDouble(prefix + "dValue", dValue);
        }

        @Override
        public void process(double time) {
            double error = target.getValue() - hit.getValue();
            iStack += error * time * i.getValue();
            dValue = (error - oldError) / time;

            if (iStack > 1.0) {
                iStack = 1.0;
            }
            if (iStack < 0.0) {
                iStack = 0.0;
            }
            oldError = error;
        }

        @Override
        public void setOperator(IValue[] values) {
            this.target = values[0];
            this.hit = values[1];
            this.p = values[2];
            this.i = values[3];
            this.d = values[4];
        }

        @Override
        public int getRedstoneCost() {
            return 12;
        }
    }

    public static class PidMinMax extends Pid {
        private IValue min;
        private IValue max;

        @Override
        public double getValue() {
            return Math.max(min.getValue(), Math.min(max.getValue(), super.getValue()));
        }

        @Override
        public void setOperator(IValue[] values) {
            super.setOperator(values);
            this.min = values[5];
            this.max = values[6];
        }

        @Override
        public int getRedstoneCost() {
            return super.getRedstoneCost() + 2;
        }
    }

    public static class Min extends OperatorAB {
        @Override
        public double getValue() {
            return Math.min(a.getValue(), b.getValue());
        }

        @Override
        public void setOperator(IValue[] values) {
            this.a = values[1];
            this.b = values[0];
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    public static class Max extends OperatorAB {
        @Override
        public double getValue() {
            return Math.max(a.getValue(), b.getValue());
        }

        @Override
        public void setOperator(IValue[] values) {
            this.a = values[1];
            this.b = values[0];
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    public static class Rs implements IOperator, ISolverState {
        private boolean state;
        private IValue set;
        private IValue reset;

        @Override
        public double getValue() {
            if (set.getValue() > 0.6) {
                state = true;
            }
            if (reset.getValue() > 0.6) {
                state = false;
            }
            return state ? 1.0 : 0.0;
        }

        @Override
        public void readState(StateStore store, String prefix) {
            state = store.getBoolean(prefix + "state");
        }

        @Override
        public void writeState(StateStore store, String prefix) {
            store.putBoolean(prefix + "state", state);
        }

        @Override
        public void setOperator(IValue[] values) {
            this.reset = values[0];
            this.set = values[1];
        }

        @Override
        public int getRedstoneCost() {
            return 3;
        }
    }

    public static class RC implements IOperator, ISolverState, ISolverProcess {
        private double state;
        private IValue tao;
        private IValue input;

        @Override
        public double getValue() {
            return state;
        }

        @Override
        public void process(double time) {
            double effectiveTao = Math.max(time, tao.getValue());
            state += (input.getValue() - state) / effectiveTao * time;
        }

        @Override
        public void readState(StateStore store, String prefix) {
            state = store.getDouble(prefix + "state");
        }

        @Override
        public void writeState(StateStore store, String prefix) {
            store.putDouble(prefix + "state", state);
        }

        @Override
        public void setOperator(IValue[] values) {
            this.tao = values[0];
            this.input = values[1];
        }

        @Override
        public int getRedstoneCost() {
            return 3;
        }
    }

    public static class If implements IOperator {
        private IValue condition;
        private IValue thenValue;
        private IValue elseValue;

        @Override
        public double getValue() {
            return condition.getValue() > 0.5 ? thenValue.getValue() : elseValue.getValue();
        }

        @Override
        public void setOperator(IValue[] values) {
            this.condition = values[0];
            this.thenValue = values[1];
            this.elseValue = values[2];
        }

        @Override
        public int getRedstoneCost() {
            return 2;
        }
    }

    /**
     * Estimates normalized battery state-of-charge from normalized terminal voltage.
     */
    public static class BatteryCharge implements IOperator {
        private static final double[] DEFAULT_VOLTAGE_TABLE = {0.000, 0.9, 1.0, 1.025, 1.04, 1.05, 2.0};
        private static final double DEFAULT_X_MAX = 6.0 / 5.0;
        private static volatile DoubleUnaryOperator voltageCurve = BatteryCharge::defaultVoltageCurve;

        private final double eMax;
        private IValue probe;

        public BatteryCharge() {
            DoubleUnaryOperator curve = voltageCurve;
            double dq = 0.001;
            double q = 0.0;
            double total = 0.0;
            while (q <= 1.0) {
                total += curve.applyAsDouble(q) * dq;
                q += dq;
            }
            this.eMax = total;
        }

        public static void setVoltageCurve(DoubleUnaryOperator curve) {
            voltageCurve = Objects.requireNonNull(curve, "curve");
        }

        public static void resetDefaultVoltageCurve() {
            voltageCurve = BatteryCharge::defaultVoltageCurve;
        }

        private static double defaultVoltageCurve(double x) {
            if (x <= 0.0) {
                return DEFAULT_VOLTAGE_TABLE[0];
            }
            if (x >= DEFAULT_X_MAX) {
                return DEFAULT_VOLTAGE_TABLE[DEFAULT_VOLTAGE_TABLE.length - 1];
            }
            int segments = DEFAULT_VOLTAGE_TABLE.length - 1;
            double scaled = (x / DEFAULT_X_MAX) * segments;
            int idx = Math.min((int) scaled, segments - 1);
            double frac = scaled - idx;
            return DEFAULT_VOLTAGE_TABLE[idx] + frac * (DEFAULT_VOLTAGE_TABLE[idx + 1] - DEFAULT_VOLTAGE_TABLE[idx]);
        }

        @Override
        public void setOperator(IValue[] values) {
            this.probe = values[0];
        }

        @Override
        public int getRedstoneCost() {
            return 8;
        }

        @Override
        public double getValue() {
            double probeU = probe.getValue();
            if (probeU > 1.5) {
                return 1.0;
            }
            DoubleUnaryOperator curve = voltageCurve;
            double q = 0.0;
            double dq = 0.001;
            double e = 0.0;
            while (curve.applyAsDouble(q) < probeU) {
                e += curve.applyAsDouble(q) * dq;
                q += dq;
                if (q > DEFAULT_X_MAX) {
                    break;
                }
            }
            return e / eMax;
        }
    }

    /**
     * Rescales input values: {@code scale(X, in0, in1, out0, out1) = (X - in0) / (in1 - in0) * (out1 - out0) + out0}.
     */
    public static class Scale implements IOperator {
        private IValue x;
        private IValue in0;
        private IValue in1;
        private IValue out0;
        private IValue out1;

        @Override
        public void setOperator(IValue[] values) {
            this.x = values[0];
            this.in0 = values[1];
            this.in1 = values[2];
            this.out0 = values[3];
            this.out1 = values[4];
        }

        @Override
        public int getRedstoneCost() {
            return 5;
        }

        @Override
        public double getValue() {
            double xv = x.getValue();
            double in0v = in0.getValue();
            double in1v = in1.getValue();
            double out0v = out0.getValue();
            double out1v = out1.getValue();
            return (xv - in0v) / (in1v - in0v) * (out1v - out0v) + out0v;
        }
    }
}
