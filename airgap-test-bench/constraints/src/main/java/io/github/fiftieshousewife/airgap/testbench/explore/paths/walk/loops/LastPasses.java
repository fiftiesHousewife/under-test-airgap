package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The branch a merge takes where a loop over a list's items sets its value: the branch the loop's last pass that
 * reached one took, else a branch set before the loop. A loop the run left is judged over the passes it went round;
 * one it is in, over the passes before this one, and this one where both agree, as a branch this pass reached may come
 * before the value is read or after it. Loops one inside another are judged the outermost first. A branch set where no
 * pass decides it, inside the loop on a condition that reads no item or on conditions of its own that may hold, as
 * after the loop, leaves the merge undecided. A branch is NONE
 * where no branch's conditions hold, and UNDECIDED where whether one is taken is undecided.
 */
public final class LastPasses {

    public static final int NONE = -1;
    public static final int UNDECIDED = -2;
    private final Merge p;
    private final Judged j;

    /** What the judge does for the merge. */
    public interface Judged {

        /** @return the branch taken, judged on the ways that pass the test, or NONE or UNDECIDED */
        int taken(Merge p, Predicate<List<Condition>> ways);

        /** @return what is judged while the loop holds its item at the pass, UNDECIDED where it has no such item */
        int heldFor(Each loop, int pass, IntSupplier judged);

        /** @return the pass each loop holds an item at now */
        Map<Each, Integer> held();

        /** @return the last pass of a loop the run left, while the loops around it hold their passes now */
        OptionalInt lastPass(Each loop);
    }

    private LastPasses(final Merge p, final Judged j) {
        this.p = p;
        this.j = j;
    }

    /** @return the branch the merge takes, or NONE or UNDECIDED */
    public static int chosen(final Merge p, final Judged j) {
        return new LastPasses(p, j).chosen(Collections.emptyMap());
    }

    // Judged on the ways that read each loop split on where it says, and don't read it where it says not
    private int chosen(final Map<Each, Boolean> split) {
        final Optional<Each> loop = outermost(split);
        if (!loop.isPresent()) {
            return j.taken(p, way -> fits(way, split));
        }
        final Each e = loop.get();
        if (crossesWithout(split, e)) {
            return UNDECIDED;
        }
        final Integer at = j.held().get(e);
        if (at != null) {
            return inPass(split, e, at);
        }
        final OptionalInt last = j.lastPass(e);
        return last.isPresent() ? lastPass(split, e, last.getAsInt()) : UNDECIDED;
    }

    private int inPass(final Map<Each, Boolean> split, final Each e, final int at) {
        final int now = chosen(with(split, e, true));
        if (now == UNDECIDED) {
            return UNDECIDED;
        }
        final int before = lastPass(split, e, at - 1);
        return now == NONE || now == before ? before : UNDECIDED;
    }

    private int lastPass(final Map<Each, Boolean> split, final Each e, final int top) {
        for (int pass = top; pass >= 0; pass--) {
            final int taken = j.heldFor(e, pass, () -> chosen(with(split, e, true)));
            if (taken != NONE) {
                return taken;
            }
        }
        return chosen(with(split, e, false));
    }

    // Whether a branch may be set where no pass decides it: on a way through the loop that reads no item of it, or
    // reads it without passing its test, or on a way of its own conditions that reads neither and may hold, which may
    // come after the loop as well as before it
    private boolean crossesWithout(final Map<Each, Boolean> split, final Each e) {
        final boolean crossing = p.getWhen()
                .stream()
                .flatMap(List::stream)
                .filter(way -> fits(way, split))
                .anyMatch(way -> WayTerms.reads(way, e) != WayTerms.passesTest(way, e));
        return crossing || j.taken(p, way -> fits(way, split) && !way.isEmpty() && !WayTerms.reads(way, e)
                && !WayTerms.passesTest(way, e)) != NONE;
    }

    // A loop the ways read whose list reads no other such loop's item
    private Optional<Each> outermost(final Map<Each, Boolean> split) {
        final List<Each> loops = p.getWhen()
                .stream()
                .flatMap(List::stream)
                .filter(way -> fits(way, split))
                .flatMap(WayTerms::items)
                .filter(e -> !split.containsKey(e))
                .distinct()
                .collect(Collectors.toList());
        return loops.stream()
                .filter(e -> loops.stream().noneMatch(o -> !o.equals(e) && Terms.within(e.getOf()).anyMatch(o::equals)))
                .findFirst();
    }

    private static boolean fits(final List<Condition> way, final Map<Each, Boolean> split) {
        return split.entrySet()
                .stream()
                .allMatch(s -> WayTerms.reads(way, s.getKey()) == s.getValue());
    }

    private static Map<Each, Boolean> with(final Map<Each, Boolean> split, final Each e, final boolean reads) {
        final Map<Each, Boolean> out = new HashMap<>(split);
        out.put(e, reads);
        return out;
    }
}
