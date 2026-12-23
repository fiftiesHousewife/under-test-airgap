package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

// The spike's judging of a path, and its evaluation of a value, on the body the solver holds
final class Judging {

    private static final int VERDICTS_KEPT = 32;
    final Set<String> anyBody = new TreeSet<>();
    final BodyHashes hashes;
    long judged;
    long remembered;
    private final Map<PathTo, Map<Long, State>> verdicts = new IdentityHashMap<>();
    private final Map<PathTo, Boolean> bodyRead = new IdentityHashMap<>();
    private final Solve s;

    Judging(final Solve s) {
        this.s = s;
        this.hashes = new BodyHashes(s);
    }

    State state(final PathTo p) {
        if (System.nanoTime() > s.deadline) {
            return State.MAYBE;
        }
        if (s.key != null) {
            return judge(p);
        }
        final long values = hashes.of(p);
        final Map<Long, State> seen = verdicts.computeIfAbsent(p, ignoredQ -> recent());
        final State known = seen.get(values);
        if (known != null) {
            remembered++;
            return known;
        }
        judged++;
        final State now = judge(p);
        seen.put(values, now);
        return now;
    }

    State judge(final PathTo p) {
        if (!bodyRead.computeIfAbsent(p, Judging::readsBody)) {
            noteIfFiresWhateverTheBody(p);
            return State.CLEAR;
        }
        if (hashes.onKeys(p)) {
            return keysState(p);
        }
        final Tally tally = new Tally(false);
        for (final Condition c : p.getConditions()) {
            if (!tally.add(s.evaluating.eval(c))) {
                return State.CLEAR;
            }
        }
        return tally.state();
    }

    State keysState(final PathTo p) {
        final List<Condition> onKey = p.getConditions()
                .stream()
                .filter(EachKeys::readsKeys)
                .collect(Collectors.toList());
        final Tally others = new Tally(false);
        for (final Condition c : p.getConditions()) {
            if (!EachKeys.readsKeys(c) && !others.add(s.evaluating.eval(c))) {
                return State.CLEAR;
            }
        }
        if (onKey.stream().anyMatch(c -> !String.valueOf(c).contains("eachKey(body)"))) {
            return State.MAYBE;
        }
        return overKeys(onKey, others.unknown);
    }

    // The worst verdict over the body's keys: fires if it fires for one key, may fire if it may for one
    private State overKeys(final List<Condition> onKey, final boolean unknownOnce) {
        State best = State.CLEAR;
        for (final String k : new ArrayList<>(s.body.keySet())) {
            final State one = forKey(k, onKey, unknownOnce);
            if (one == State.FIRES) {
                return State.FIRES;
            }
            best = one == State.MAYBE ? State.MAYBE : best;
        }
        return best;
    }

    private State forKey(final String k, final List<Condition> onKey, final boolean unknownOnce) {
        s.key = k;
        try {
            final Tally tally = new Tally(unknownOnce);
            for (final Condition c : onKey) {
                if (!tally.add(s.evaluating.eval(c))) {
                    return State.CLEAR;
                }
            }
            return tally.unknown ? State.MAYBE : State.FIRES;
        } finally {
            s.key = null;
        }
    }

    private void noteIfFiresWhateverTheBody(final PathTo p) {
        if (p.getConditions().stream().allMatch(c -> Boolean.TRUE.equals(s.evaluating.eval(c)))) {
            anyBody.add(p.getSite().getWhere() + " " + p.getSite().getCode());
        }
    }

    private static boolean readsBody(final PathTo p) {
        return p.getConditions()
                .stream()
                .anyMatch(c -> BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight()));
    }

    // The verdicts of the last few bodies a path was judged on
    private static Map<Long, State> recent() {
        return new LinkedHashMap<Long, State>(16, 0.75f, true) {
            private static final long serialVersionUID = 1L;

            @Override
            protected boolean removeEldestEntry(final Map.Entry<Long, State> eldest) {
                return size() > VERDICTS_KEPT;
            }
        };
    }

    // How a path to an error site stands on the body held: taken, perhaps taken, or not taken
    enum State { FIRES, MAYBE, CLEAR }
}
