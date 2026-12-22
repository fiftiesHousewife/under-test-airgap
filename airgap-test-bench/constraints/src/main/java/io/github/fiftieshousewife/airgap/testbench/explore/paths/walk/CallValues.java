package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.JsonMaps;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.objectweb.asm.tree.MethodInsnNode;

// The term a call leaves: a read of the request's body, an element of a collection made here, what the method called
// returns when the walk can follow it, or else the call itself
final class CallValues {

    static final Set<String> PASS_THROUGH = new HashSet<>(Arrays.asList("getAsString",
            "getAsJsonPrimitive", "getAsJsonObject", "trim", "getAsLong", "getAsInt", "getAsBigDecimal",
            "getAsJsonArray", "asText", "asLong", "asInt", "asList"));
    static final Set<String> READS = new HashSet<>(Arrays.asList("get", "next", "getFirst", "getLast", "peek",
            "poll", "pop", "element", "orElseThrow"));
    private static final Set<String> JSON_MEMBERS = new HashSet<>(Arrays.asList("get", "has", "path",
            "getAsJsonArray", "getAsJsonObject"));
    private static final Set<String> KEY_STEPS = new HashSet<>(Arrays.asList("iterator", "next", "getKey", "stream"));
    private static final Set<String> ITERATION = new HashSet<>(Arrays.asList("iterator", "next"));
    private static final Set<String> STILL_COLLECTED = new HashSet<>(Arrays.asList("iterator", "stream",
            "listIterator"));
    private static final String PERSISTENCE_GET = "_persistence_get_";

    private final MethodWalk w;
    private final List<Function<Invocation, Term>> readings;

    CallValues(final MethodWalk w) {
        this.w = w;
        this.readings = Arrays.asList(this::bodyRead, this::mapRead, this::firstOfJson, this::each, this::keyStep,
                this::item, this::typedRead, this::passedThrough, this::element, this::keyOfEntry, this::boxed,
                this::persisted);
    }

    Term callExpr(final int i, final MethodInsnNode mi) {
        final Invocation c = new Invocation(w.values, i, mi);
        return readings.stream()
                .map(r -> r.apply(c))
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(() -> w.callSites.returnedBy(c));
    }

    static Term elementOf(final Term recv, final String name) {
        if (!(recv instanceof Collected)) {
            return null;
        }
        final Collected c = (Collected) recv;
        if (READS.contains(name)) {
            return c.element();
        }
        return STILL_COLLECTED.contains(name) ? c : null;
    }

    private Term bodyRead(final Invocation c) {
        final boolean read = c.isJson() && JSON_MEMBERS.contains(c.name()) && c.takesOneObject();
        return read ? new BodyRead(c.arguments.get(0), c.receiver, "has".equals(c.name()) ? "has" : "get") : null;
    }

    private Term mapRead(final Invocation c) {
        return JsonMaps.read(c.receiver, c.name(), c.arguments);
    }

    private Term firstOfJson(final Invocation c) {
        return c.isJson() && "get".equals(c.name()) && c.arguments.size() == 1 ? new FirstItem(c.receiver) : null;
    }

    // Each key of a map the walk iterates, or each item of a list a loop takes from an iterator made before it; an
    // iterator made in the loop gives its first item each time round
    private Term each(final Invocation c) {
        if (isKeys(c)) {
            return Each.key(c.receiver);
        }
        final boolean eachTime = c.iterated() != null && w.reaching.loops.isInLoopAfter(w.values.madeAt(c.at), c.at);
        return eachTime ? Each.itemOf(c.iterated(), w.place(c.at)) : null;
    }

    private static boolean isKeys(final Invocation c) {
        return c.receiver != null && ("keySet".equals(c.name()) || "entrySet".equals(c.name()));
    }

    private Term keyStep(final Invocation c) {
        return Each.isKey(c.receiver) && KEY_STEPS.contains(c.name()) ? c.receiver : null;
    }

    private Term item(final Invocation c) {
        if (!isItem(c.receiver) || !ITERATION.contains(c.name())) {
            return null;
        }
        return c.receiver instanceof FirstItem ? c.receiver : new FirstItem(c.receiver);
    }

    private Term typedRead(final Invocation c) {
        if (c.hasNoArguments() && TypedReads.TYPED.containsKey(c.name()) && isItem(c.receiver) && c.isJson()) {
            w.typed.add(c.at, TypedReads.TYPED.get(c.name()), c.receiver);
        }
        return null;
    }

    private Term passedThrough(final Invocation c) {
        final boolean passes = c.receiver != null && c.hasNoArguments();
        return passes && (PASS_THROUGH.contains(c.name()) || c.isSameValue()) ? c.receiver : null;
    }

    private Term element(final Invocation c) {
        return elementOf(c.receiver, c.name());
    }

    private Term keyOfEntry(final Invocation c) {
        final boolean onKeys = c.receiver instanceof CallTo && Each.isKey(((CallTo) c.receiver).getReceiver());
        return onKeys ? ((CallTo) c.receiver).getReceiver() : null;
    }

    private Term boxed(final Invocation c) {
        final boolean valueOf = c.receiver == null && "valueOf".equals(c.name()) && c.arguments.size() == 1;
        return valueOf && c.call.owner.startsWith("java/lang/") ? c.arguments.get(0) : null;
    }

    private Term persisted(final Invocation c) {
        final boolean getter = c.receiver != null && c.hasNoArguments() && c.name().startsWith(PERSISTENCE_GET);
        return getter ? w.fields.ownField(c.name().substring(PERSISTENCE_GET.length()), c.receiver) : null;
    }

    static boolean isItem(final Term t) {
        return t instanceof BodyRead || t instanceof FirstItem;
    }
}
