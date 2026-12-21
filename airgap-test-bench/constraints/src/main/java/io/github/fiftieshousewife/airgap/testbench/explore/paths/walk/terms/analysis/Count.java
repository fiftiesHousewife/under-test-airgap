package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashSet;
import java.util.Set;

/**
 * A count of terms' nodes measured together: the parts counted already, each counted in full once, and the size past
 * which counting stops, as all that matters then is that the terms are larger than it.
 */
public final class Count {

    private final Set<Term> seen = new HashSet<>();
    private final int stop;
    private final boolean eachRepeat;

    private Count(final int stop, final boolean eachRepeat) {
        this.stop = stop;
        this.eachRepeat = eachRepeat;
    }

    /** @return a count stopping past the size, each part repeated counted once */
    public static Count upTo(final int stop) {
        return new Count(stop, false);
    }

    // A count stopping past the size, each part counted again wherever it is repeated
    static Count eachRepeatUpTo(final int stop) {
        return new Count(stop, true);
    }

    boolean isPast(final int sofar) {
        return sofar > stop;
    }

    boolean countsEachRepeat() {
        return eachRepeat;
    }

    // Whether the part was counted already, noting it as counted
    boolean isCountedAlready(final Term e) {
        return !seen.add(e);
    }
}
