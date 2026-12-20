package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Comparing;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
        m.put("getAsJsonArray", (r, ignoredArgs) -> r);
        m.put("getAsJsonObject", (r, ignoredArgs) -> r);
        m.put("next", (r, ignoredArgs) -> next(r));
        m.put("getAsBoolean", (r, ignoredArgs) -> asBoolean(r));
        m.put("isJsonObject", (r, ignoredArgs) -> r instanceof Map);
        m.put("isJsonArray", (r, ignoredArgs) -> r instanceof List);
        m.put("isJsonNull", (r, ignoredArgs) -> r == null);
        m.put("isJsonPrimitive", (r, ignoredArgs) -> !(r instanceof Map) && !(r instanceof List));
        m.put("name", (r, ignoredArgs) -> r instanceof Enum ? ((Enum<?>) r).name() : NOT_KNOWN);
        return m;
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
