package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.OpcodeNames;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Comparing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;

// An operation of the bytecode's evaluated on values: a length, a number converted to another type as the JVM converts
// it (i2d, l2i, d2i and the rest, made by the type each ends with), an item of a list, a comparison or a sum, and text
// joined from parts
final class Operations {

    private static final char PART = '\u0001';
    private static final Map<String, BinaryOperator<Number>> SUMS = sumsByOperator();
    private static final Map<String, UnaryOperator<Object>> OF_ONE = ofOneByOperator();

    private final Evaluating evaluating;

    Operations(final Evaluating evaluating) {
        this.evaluating = evaluating;
    }

    Object op(final Operation o, final int d) throws Exception {
        final Object a = asList(evaluating.evaluate(o.getLeft(), d + 1));
        if (a == Solve.UNKNOWN || o.getOperator().startsWith("instanceof")) {
            return Solve.UNKNOWN;
        }
        final UnaryOperator<Object> ofOne = OF_ONE.get(o.getOperator());
        if (ofOne != null) {
            return ofOne.apply(a);
        }
        final Object b = evaluating.evaluate(o.getRight(), d + 1);
        return "[]".equals(o.getOperator()) ? item(a, b) : numeric(o.getOperator(), a, b);
    }

    private static Object numeric(final String operator, final Object a, final Object b) {
        final Object x = Comparing.norm(a);
        final Object y = Comparing.norm(b);
        if (!(x instanceof Number) || !(y instanceof Number)) {
            return Solve.UNKNOWN;
        }
        return arithmetic(operator, (Number) x, (Number) y);
    }

    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Evaluating runs the application's own code, which may throw anything; the solve catches"
                    + " each where it judges a condition")
    Object concat(final Joined c, final int d) throws Exception {
        final StringBuilder out = new StringBuilder();
        final Iterator<Term> parts = c.getParts().iterator();
        for (final char ch : c.getRecipe().toCharArray()) {
            final Object v = ch == PART ? next(parts, d) : ch;
            if (v == Solve.UNKNOWN) {
                return Solve.UNKNOWN;
            }
            out.append(v);
        }
        return out.toString();
    }

    private Object next(final Iterator<Term> parts, final int d) throws Exception {
        return parts.hasNext() ? evaluating.evaluate(parts.next(), d + 1) : Solve.UNKNOWN;
    }

    private static Object asList(final Object a) {
        return a != null && a != Solve.UNKNOWN && a.getClass().isArray() ? Reflected.arrayList(a) : a;
    }

    private static Object item(final Object a, final Object at) {
        if (!(a instanceof List) || !(Comparing.norm(at) instanceof Number)) {
            return Solve.UNKNOWN;
        }
        final int n = ((Number) Comparing.norm(at)).intValue();
        final List<?> l = (List<?>) a;
        return n >= 0 && n < l.size() ? l.get(n) : new Thrown(new ArrayIndexOutOfBoundsException(n));
    }

    private static Object arithmetic(final String operator, final Number x, final Number y) {
        final BinaryOperator<Number> sum = SUMS.get(operator);
        return sum == null ? Solve.UNKNOWN : sum.apply(x, y);
    }

    private static Map<String, BinaryOperator<Number>> sumsByOperator() {
        final Map<String, BinaryOperator<Number>> m = new HashMap<>();
        m.put("cmp", (x, y) -> Double.compare(x.doubleValue(), y.doubleValue()));
        m.put("iadd", (x, y) -> x.longValue() + y.longValue());
        m.put("isub", (x, y) -> x.longValue() - y.longValue());
        m.put("imul", (x, y) -> x.longValue() * y.longValue());
        m.put("ladd", m.get("iadd"));
        m.put("lsub", m.get("isub"));
        m.put("lmul", m.get("imul"));
        return m;
    }

    private static Map<String, UnaryOperator<Object>> ofOneByOperator() {
        final Map<String, Function<Number, Object>> to = new HashMap<>();
        to.put("i", Number::intValue);
        to.put("l", Number::longValue);
        to.put("f", Number::floatValue);
        to.put("d", Number::doubleValue);
        to.put("b", n -> (byte) n.intValue());
        to.put("c", n -> (char) n.intValue());
        to.put("s", n -> (short) n.intValue());
        final Map<String, UnaryOperator<Object>> m = new HashMap<>();
        m.put("length", Operations::length);
        IntStream.rangeClosed(Opcodes.I2L, Opcodes.I2S)
                .mapToObj(OpcodeNames::of)
                .forEach(name -> m.put(name, a -> converted(a, to.get(name.substring(name.length() - 1)))));
        return m;
    }

    private static Object converted(final Object a, final Function<Number, Object> made) {
        final Object n = Comparing.norm(a);
        return n instanceof Number ? made.apply((Number) n) : Solve.UNKNOWN;
    }

    private static Object length(final Object a) {
        if (a instanceof String) {
            return ((String) a).length();
        }
        return a instanceof List ? (Object) ((List<?>) a).size() : Solve.UNKNOWN;
    }
}
