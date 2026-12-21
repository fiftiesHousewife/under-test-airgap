package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The ways to an instruction, each the conditions on the branches taken, up to the most listed. Past them, one more
 * way stands for the rest: a condition nothing decides, so no check on the ways listed rules the instruction out. A way
 * that already stands for the rest is always listed, so the conditions met after it are kept.
 */
public final class Ways {

    public static final Condition UNLISTED = new Condition("==", new Unknown("one of the ways not listed"),
            new Const(1));

    private final List<List<Condition>> kept = new ArrayList<>();
    private final int mostKept;
    private boolean cut;

    public Ways(final int most) {
        this.mostKept = most;
    }

    /** Lists the way, or notes there are more than are listed. */
    public void add(final List<Condition> conj) {
        if (kept.size() < mostKept || conj.contains(UNLISTED)) {
            kept.add(conj);
        } else {
            cut = true;
        }
    }

    /** @return whether a way was met past the most listed */
    public boolean isCut() {
        return cut;
    }

    public int most() {
        return mostKept;
    }

    /** @return each way listed, one for the rest where more were met, and one with no conditions where none was */
    public List<List<Condition>> listed() {
        final List<List<Condition>> out = new ArrayList<>(kept);
        if (cut) {
            out.add(Collections.singletonList(UNLISTED));
        }
        if (out.isEmpty()) {
            out.add(Collections.emptyList());
        }
        return out;
    }

    /** @return whether the way was listed already */
    public boolean has(final List<Condition> conj) {
        return kept.contains(conj);
    }
}
