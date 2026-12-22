package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The loops over a list's items a run is in, the outermost first, each with its pass, and the last pass of each loop it
 * left, by the loop's item and the pass each loop around it was in then; NONE where it is in none and has left none.
 * Never changed: each step makes new rounds.
 */
public final class Rounds {

    public static final Rounds NONE = new Rounds(Collections.emptyList(), Collections.emptyMap());
    private final List<Round> in;
    private final Map<List<Object>, Integer> left;

    private Rounds(final List<Round> in, final Map<List<Object>, Integer> left) {
        this.in = in;
        this.left = left;
    }

    /** @return each loop's item the run is in, the outermost first, with its pass */
    public Map<Each, Integer> active() {
        final Map<Each, Integer> out = new LinkedHashMap<>();
        in.forEach(r -> out.put(r.getItem(), r.getPass()));
        return out;
    }

    /** @return the last pass of the loop the run left while the loops around it were in the passes given */
    public OptionalInt lastPass(final Each item, final Map<Each, Integer> outer) {
        final Integer pass = left.get(Arrays.asList(item, outer));
        return pass == null ? OptionalInt.empty() : OptionalInt.of(pass);
    }

    /** @return what tells these rounds from others where a value is remembered, empty for none */
    public Map<Object, Object> key() {
        final Map<Object, Object> out = new HashMap<>(left);
        out.putAll(active());
        return out;
    }

    /** @return the pass the run starts at the loop's test: the next, or the first where it is not in the loop */
    public int passAt(final Object test, final Object call) {
        return current(test, call) ? in.get(in.size() - 1).getPass() + 1 : 0;
    }

    /** @return the rounds outside the loop whose test is given */
    public Rounds outside(final Object test, final Object call) {
        return current(test, call) ? new Rounds(in.subList(0, in.size() - 1), left) : this;
    }

    /** @return these rounds with a pass round a loop inside them */
    public Rounds round(final Round r) {
        final List<Round> more = new ArrayList<>(in);
        more.add(r);
        return new Rounds(more, left);
    }

    /** @return these rounds with the loop left after its pass given */
    public Rounds ended(final Round r) {
        final Map<List<Object>, Integer> more = new HashMap<>(left);
        more.put(Arrays.asList(r.getItem(), r.getOuter()), r.getPass());
        return new Rounds(in, more);
    }

    /** @return these rounds with each loop the test says the run is no longer in left after its pass */
    public Rounds leaving(final Predicate<Round> stays) {
        final List<Round> kept = in.stream()
                .filter(stays)
                .collect(Collectors.toList());
        if (kept.size() == in.size()) {
            return this;
        }
        Rounds out = new Rounds(kept, left);
        for (final Round r : in) {
            out = stays.test(r) ? out : out.ended(r);
        }
        return out;
    }

    private boolean current(final Object test, final Object call) {
        final Round last = in.isEmpty() ? null : in.get(in.size() - 1);
        return last != null && last.getTest() == test && last.getCall() == call;
    }
}
