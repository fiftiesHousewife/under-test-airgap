package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Comparing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

// The calls on a value the solve answers by their meaning rather than by running them: equality, emptiness, size and
// membership of collections, and the questions a JSON tree is asked, on the body's maps and lists
final class KnownCalls {

    static final Object NOT_KNOWN = new Object();
    private static final Map<String, Meaning> MEANING_OF = meanings();

    private KnownCalls() {
    }

    static Object answer(final Object recv, final String name, final List<Object> args) {
        if ("row".equals(recv)) {
            return Solve.UNKNOWN;
        }
        final Meaning meaning = MEANING_OF.get(name);
        return meaning == null ? NOT_KNOWN : meaning.answer(recv, args);
    }

    private static Map<String, Meaning> meanings() {
        final Map<String, Meaning> m = new HashMap<>();
        m.put("equals", KnownCalls::equalsOne);
        m.put("isEmpty", (r, ignoredArgs) -> isEmpty(r));
        m.put("size", (r, ignoredArgs) -> size(r));
        m.put("contains", KnownCalls::containsOne);
        m.put("hasNext", (r, ignoredArgs) -> hasNext(r));
        m.put("iterator", (r, ignoredArgs) -> r);
        m.put("next", (r, ignoredArgs) -> next(r));
        m.put("name", (r, ignoredArgs) -> r instanceof Enum ? ((Enum<?>) r).name() : NOT_KNOWN);
        jsonMeanings(m);
        return m;
    }

    private static void jsonMeanings(final Map<String, Meaning> m) {
        onJson(m, "getAsJsonArray", r -> r);
        onJson(m, "getAsJsonObject", r -> r);
        onJson(m, "getAsBoolean", KnownCalls::asBoolean);
        onJson(m, "isJsonObject", r -> r instanceof Map);
        onJson(m, "isJsonArray", r -> r instanceof List);
        onJson(m, "isJsonNull", r -> r == null);
        onJson(m, "isJsonPrimitive", r -> !(r instanceof Map) && !(r instanceof List));
        onJson(m, "isNumber", r -> r instanceof Number);
        onJson(m, "isString", r -> r instanceof String);
        onJson(m, "isBoolean", r -> r instanceof Boolean);
    }

    // A JSON reader's call, known only on the solve's own JSON values; on a real reader's object it is made for real
    private static void onJson(final Map<String, Meaning> m, final String name, final Function<Object, Object> f) {
        m.put(name, (r, ignoredArgs) -> isJsonValue(r) ? f.apply(r) : NOT_KNOWN);
    }

    private static boolean isJsonValue(final Object r) {
        return r == null || r instanceof Map || r instanceof List || isJsonLeaf(r);
    }

    private static boolean isJsonLeaf(final Object r) {
        return r instanceof String || r instanceof Number || r instanceof Boolean;
    }

    private static Object equalsOne(final Object recv, final List<Object> args) {
        return args.size() == 1 ? equal(recv, args.get(0)) : NOT_KNOWN;
    }

    private static Object containsOne(final Object recv, final List<Object> args) {
        return recv instanceof Collection && args.size() == 1 ? contains((Collection<?>) recv, args.get(0)) : NOT_KNOWN;
    }

    private static Object size(final Object recv) {
        return recv instanceof Collection ? (Object) ((Collection<?>) recv).size() : NOT_KNOWN;
    }

    private static boolean hasNext(final Object recv) {
        return recv instanceof List ? !((List<?>) recv).isEmpty() : recv != null;
    }

    private static Object next(final Object recv) {
        return recv instanceof List ? first((List<?>) recv) : NOT_KNOWN;
    }

    private static Object asBoolean(final Object recv) {
        return recv instanceof Boolean ? recv : recv != null && Boolean.parseBoolean(String.valueOf(recv));
    }

    private static Object equal(final Object recv, final Object other) {
        return Objects.equals(Comparing.norm(recv), Comparing.norm(other))
                || recv != null && other != null && Calling.keyOf(recv).equals(Calling.keyOf(other));
    }

    private static Object isEmpty(final Object recv) {
        if (recv instanceof String) {
            return ((String) recv).isEmpty();
        }
        if (recv instanceof Collection) {
            return ((Collection<?>) recv).isEmpty();
        }
        return recv instanceof Map ? (Object) ((Map<?, ?>) recv).isEmpty() : NOT_KNOWN;
    }

    private static boolean contains(final Collection<?> in, final Object wanted) {
        return in.stream().anyMatch(x -> same(x, wanted));
    }

    private static boolean same(final Object x, final Object wanted) {
        return Objects.equals(Comparing.norm(x), Comparing.norm(wanted))
                || sameNumber(x, wanted)
                || String.valueOf(x).equals(String.valueOf(wanted));
    }

    private static boolean sameNumber(final Object x, final Object wanted) {
        return Constants.isSameNumber(x, wanted);
    }

    private static Object first(final List<?> l) {
        return l.isEmpty() ? null : l.get(0);
    }

    // What one method means, on its receiver and its arguments
    @FunctionalInterface
    private interface Meaning {

        Object answer(Object recv, List<Object> args);
    }
}
