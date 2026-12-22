package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// A call the solve meets: answered by its meaning where the body holds the receiver, else run in the application, and
// remembered for the body held
final class Calling {

    private static final Set<String> LISTS = new HashSet<>(Arrays.asList("asList", "of", "copyOf"));
    private static final List<Class<?>> PLAIN = Arrays.asList(CharSequence.class, Number.class, Boolean.class,
            Enum.class, TemporalAccessor.class, Locale.class);
    private final Map<String, Object> runs = new HashMap<>();
    private final Solve s;

    Calling(final Solve s) {
        this.s = s;
    }

    // A row taken as made is unknown. Any other call is run: a statement that would change rows is blocked by the
    // airgap agent while the solve runs, and the call reported as a write blocked (see BlockedWrites)
    Object called(final CallTo c, final int d) throws Exception {
        if (s.made.finds(c)) {
            return Solve.UNKNOWN;
        }
        if (isOnANewObject(c)) {
            return calledOnce(c, d);
        }
        final Object at = s.versions.keyed(c);
        final Map<Object, Object> calls = s.versions.version().calls;
        final Object known = calls.getOrDefault(at, BodyVersions.MISSING);
        return known != BodyVersions.MISSING ? known : s.versions.remembered(calls, at, calledOnce(c, d));
    }

    // A new object, or a call on one, as a builder's chain is: run again each time, never remembered, as the calls of
    // another term that shares the chain's start change the object the remembered value would be
    private static boolean isOnANewObject(final CallTo c) {
        for (Term t = c; t instanceof CallTo; t = ((CallTo) t).getReceiver()) {
            if ("<init>".equals(((CallTo) t).getName())) {
                return true;
            }
        }
        return false;
    }

    Object calledOnce(final CallTo c, final int d) throws Exception {
        final List<Object> args = new ArrayList<>();
        for (final Term x : c.getArguments()) {
            final Object v = s.evaluating.evaluate(x, d + 1);
            if (v instanceof Thrown) {
                return v;
            }
            args.add(v);
        }
        if ("<init>".equals(c.getName())) {
            return args.contains(Solve.UNKNOWN) ? Solve.UNKNOWN
                    : s.reflecting.instances.construct(c.getOwner(), c.getDescriptor(), args);
        }
        return onReceiver(c, args, d);
    }

    Object instanceCall(final Object recv, final List<Object> args, final CallTo c) {
        final Object known = KnownCalls.answer(recv, c.getName(), args);
        if (known != KnownCalls.NOT_KNOWN) {
            return known;
        }
        final Object r = s.reflecting.invoke(recv, c.getName(), args);
        return r == Solve.UNKNOWN && recv != null
                ? s.reflecting.own(Reflected.target(recv), c, args)
                : r;
    }

    static String runKey(final CallTo c, final List<Object> args) {
        final StringBuilder k = new StringBuilder(c.getOwner()).append('.')
                .append(c.getName())
                .append(c.getDescriptor());
        for (final Object x : args) {
            k.append('|').append(x == null ? "null" : x.getClass().getName() + ":" + keyOf(x));
        }
        return k.toString();
    }

    static String keyOf(final Object x) {
        if (x instanceof Map || x instanceof List) {
            return JsonWriting.of(x);
        }
        return isPlain(x) ? String.valueOf(x) : "@" + System.identityHashCode(x);
    }

    Object probeThrows(final Term e) {
        if (!(e instanceof CallTo)) {
            return Solve.UNKNOWN;
        }
        try {
            final Object r = s.evaluating.call((CallTo) e, 0);
            return r == Solve.UNKNOWN ? Solve.UNKNOWN : (Object) (r instanceof Thrown);
        } catch (Exception x) {
            return Solve.UNKNOWN;
        }
    }

    private Object onReceiver(final CallTo c, final List<Object> args, final int d) throws Exception {
        final Object recv = c.getReceiver() == null ? null : s.evaluating.evaluate(c.getReceiver(), d + 1);
        if (recv instanceof Thrown) {
            return recv;
        }
        if (args.contains(Solve.UNKNOWN)) {
            return Solve.UNKNOWN;
        }
        return c.getReceiver() == null ? staticCall(c, args) : onObject(recv, args, c);
    }

    private Object onObject(final Object recv, final List<Object> args, final CallTo c) {
        if (recv == Solve.UNKNOWN) {
            return runs.computeIfAbsent("fresh " + runKey(c, args),
                    ignoredK -> s.reflecting.instances.onFresh(c.getOwner()));
        }
        return instanceCall(recv, args, c);
    }

    private Object staticCall(final CallTo c, final List<Object> args) {
        if (isListOfOne(c, args)) {
            return args.get(0);
        }
        return runs.computeIfAbsent(runKey(c, args),
                ignoredK -> s.reflecting.probe(c, args));
    }

    // A list made of one list, as Arrays.asList and List.of make it from an array
    private static boolean isListOfOne(final CallTo c, final List<Object> args) {
        return LISTS.contains(c.getName()) && args.size() == 1 && args.get(0) instanceof List;
    }

    private static boolean isPlain(final Object x) {
        return PLAIN.stream().anyMatch(k -> k.isInstance(x));
    }
}
