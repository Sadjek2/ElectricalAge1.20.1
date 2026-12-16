package mods.eln.solver;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquationTest {
    private static final double EPS = 1e-6;

    private static Equation parse(String expr, ISymbole... symbols) {
        Equation eq = new Equation();
        eq.setUpDefaultOperatorAndMapper();
        eq.addSymbol(List.of(symbols));
        eq.preProcess(expr);
        return eq;
    }

    @Test
    void evaluatesArithmeticAndPrecedence() {
        Equation eq = parse("2 + 3 * 4 - (10 / 2)");
        assertTrue(eq.isValid());
        assertEquals(9.0, eq.getValue(), EPS);
        assertEquals(4, eq.getOperatorCount());
    }

    @Test
    void evaluatesUnaryNegationAndConstants() {
        Equation eq = parse("-2 + pi + PI");
        assertTrue(eq.isValid());
        assertEquals(-2.0 + 2.0 * Math.PI, eq.getValue(), EPS);
    }

    @Test
    void evaluatesMathAndTrigFunctions() {
        assertEquals(0.0, parse("sin(0)").getValue(), EPS);
        assertEquals(1.0, parse("cos(0)").getValue(), EPS);
        assertEquals(Math.PI / 2.0, parse("asin(1)").getValue(), EPS);
        assertEquals(0.0, parse("acos(1)").getValue(), EPS);
        assertEquals(5.0, parse("abs(-5)").getValue(), EPS);
        assertEquals(8.0, parse("pow(2, 3)").getValue(), EPS);
        assertEquals(1.0, parse("mod(7, 3)").getValue(), EPS);
        assertEquals(2.0, parse("min(5, 2)").getValue(), EPS);
        assertEquals(5.0, parse("max(2, 5)").getValue(), EPS);
    }

    @Test
    void evaluatesLogicComparisonsAndIf() {
        assertEquals(1.0, parse("5 > 3").getValue(), EPS);
        assertEquals(0.0, parse("5 < 3").getValue(), EPS);
        assertEquals(1.0, parse("1 = 0.8").getValue(), EPS);
        assertEquals(1.0, parse("1 ^ 0").getValue(), EPS);
        assertEquals(1.0, parse("1 & 1").getValue(), EPS);
        assertEquals(0.0, parse("1 & 0").getValue(), EPS);
        assertEquals(1.0, parse("0 | 1").getValue(), EPS);
        assertEquals(0.25, parse("!0.75").getValue(), EPS);
        assertEquals(42.0, parse("if(2 > 1, 42, 99)").getValue(), EPS);
        assertEquals(99.0, parse("if(0 > 1, 42, 99)").getValue(), EPS);
    }

    @Test
    void evaluatesScaleFunction() {
        Equation eq = parse("scale(5, 0, 10, 100, 200)");
        assertTrue(eq.isValid());
        assertEquals(150.0, eq.getValue(), EPS);
    }

    @Test
    void evaluatesSymbolsAndTracksUsage() {
        final double[] x = {3.0};
        ISymbole symX = new ISymbole() {
            @Override
            public String getName() {
                return "x";
            }

            @Override
            public double getValue() {
                return x[0];
            }
        };
        ConstSymbole symY = new ConstSymbole("y", 4.0);
        ConstSymbole unused = new ConstSymbole("z", 10.0);

        Equation eq = parse("x * 2 + y", symX, symY, unused);
        assertTrue(eq.isValid());
        assertTrue(eq.isSymboleUsed(symX));
        assertTrue(eq.isSymboleUsed(symY));
        assertFalse(eq.isSymboleUsed(unused));
        assertEquals(10.0, eq.getValue(), EPS);

        x[0] = 5.0;
        assertEquals(14.0, eq.getValue(), EPS);
    }

    @Test
    void evaluatesTimeSteppedOperatorsAndStatePersistence() {
        Equation ramp = parse("ramp(2)");
        assertEquals(0.25, ramp.getValue(0.5), EPS);
        assertEquals(0.75, ramp.getValue(1.0), EPS);
        assertEquals(0.25, ramp.getValue(1.0), EPS);

        InMemoryStateStore store = new InMemoryStateStore();
        ramp.writeState(store, "eq.");
        Equation restored = parse("ramp(2)");
        restored.readState(store, "eq.");
        assertEquals(0.25, restored.getValue(), EPS);
    }

    @Test
    void evaluatesIntegratorDerivatorRcAndRs() {
        final double[] reset = {0.0};
        ISymbole resetSym = new ISymbole() {
            @Override
            public String getName() {
                return "r";
            }

            @Override
            public double getValue() {
                return reset[0];
            }
        };

        Equation integ = parse("integrate(2, r)", resetSym);
        assertEquals(1.0, integ.getValue(0.5), EPS);
        assertEquals(2.0, integ.getValue(0.5), EPS);
        reset[0] = 1.0;
        assertEquals(0.0, integ.getValue(0.5), EPS);

        Equation clampedInteg = parse("integrate(5, -1, 3)");
        assertEquals(2.5, clampedInteg.getValue(0.5), EPS);
        assertEquals(3.0, clampedInteg.getValue(0.5), EPS);

        final double[] signal = {0.0};
        ISymbole sigSym = new ISymbole() {
            @Override
            public String getName() {
                return "s";
            }

            @Override
            public double getValue() {
                return signal[0];
            }
        };
        Equation deriv = parse("derivate(s)", sigSym);
        signal[0] = 2.0;
        assertEquals(4.0, deriv.getValue(0.5), EPS);

        Equation rc = parse("rc(2, 10)");
        assertEquals(2.5, rc.getValue(0.5), EPS);

        final double[] s = {0.0};
        final double[] r = {0.0};
        Equation rs = parse("rs(r, s)",
                new ISymbole() {
                    @Override
                    public String getName() {
                        return "r";
                    }

                    @Override
                    public double getValue() {
                        return r[0];
                    }
                },
                new ISymbole() {
                    @Override
                    public String getName() {
                        return "s";
                    }

                    @Override
                    public double getValue() {
                        return s[0];
                    }
                });
        assertEquals(0.0, rs.getValue(), EPS);
        s[0] = 1.0;
        assertEquals(1.0, rs.getValue(), EPS);
        s[0] = 0.0;
        assertEquals(1.0, rs.getValue(), EPS);
        r[0] = 1.0;
        assertEquals(0.0, rs.getValue(), EPS);
    }

    @Test
    void evaluatesPidAndBatteryCharge() {
        Equation pid = parse("pid(10, 0, 1, 0.5, 0.1, 0, 5)");
        double out = pid.getValue(0.5);
        assertTrue(out >= 0.0 && out <= 5.0);

        Equation emptyBat = parse("batteryCharge(0.0)");
        Equation fullBat = parse("batteryCharge(1.6)");
        assertEquals(0.0, emptyBat.getValue(), EPS);
        assertEquals(1.0, fullBat.getValue(), EPS);
    }

    @Test
    void handlesInvalidAndEmptyExpressionsSafely() {
        Equation empty = parse("");
        assertFalse(empty.isValid());
        assertEquals(0.0, empty.getValue(), EPS);
        assertEquals(0.0, empty.getValue(0.1), EPS);

        Equation invalid = parse("2 + * 3");
        assertFalse(invalid.isValid());
        assertEquals(0.0, invalid.getValue(), EPS);
    }

    private static final class InMemoryStateStore implements ISolverState.StateStore {
        private final Map<String, Double> doubles = new HashMap<>();
        private final Map<String, Boolean> booleans = new HashMap<>();

        @Override
        public double getDouble(String key) {
            return doubles.getOrDefault(key, 0.0);
        }

        @Override
        public void putDouble(String key, double value) {
            doubles.put(key, value);
        }

        @Override
        public boolean getBoolean(String key) {
            return booleans.getOrDefault(key, false);
        }

        @Override
        public void putBoolean(String key, boolean value) {
            booleans.put(key, value);
        }
    }
}
