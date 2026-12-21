package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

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

    /**
     * @param kept the values worked out already, by what each is of
     * @return the value kept for the key, or worked out, and kept only where no bound was reached while it was
     */
    public <K, V> V keptWhereNoneReached(final Map<K, V> kept, final K key, final Supplier<V> resolve) {
        final V known = kept.get(key);
        if (known != null) {
            return known;
        }
        final int before = times;
        final V value = resolve.get();
        if (times == before) {
            kept.put(key, value);
        }
        return value;
    }

    /** @return each bound told of, in order */
    public List<String> told() {
        return new ArrayList<>(toldOf);
    }
}
