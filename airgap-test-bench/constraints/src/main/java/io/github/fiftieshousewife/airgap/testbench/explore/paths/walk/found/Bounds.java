package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * The bounds path reading reached for one handler: how many, so a value worked out under one is not kept for others,
 * and those a person reading the rules is told of, by the method in full, as what lay beyond them is not in the rules.
 */
public final class Bounds {

    private final Set<String> toldOf = new TreeSet<>();
    private int times;

    /** Counts a bound reached. */
    public void reached() {
        times++;
    }

    /** Counts a bound reached, and tells of it. */
    public void reached(final MethodRef where, final String bound) {
        reached();
        toldOf.add(String.format(Locale.ROOT, "%s.%s%s %s", where.getOwner(), where.getName(), where.getDesc(), bound));
    }

    /** @return how many bounds were reached so far */
    public int count() {
        return times;
    }

    /** @return each bound told of, in order */
    public List<String> told() {
        return new ArrayList<>(toldOf);
    }
}
