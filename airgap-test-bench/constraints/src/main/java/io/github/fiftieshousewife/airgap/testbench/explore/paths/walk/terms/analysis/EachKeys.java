package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.EachKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Whether a condition or term reads each of the body's keys in turn, as a check for unsupported members does. What
 * each term was found to do is kept until {@link #forget()}, which each solve calls first.
 */
public final class EachKeys {

    private static final Map<Term, Boolean> KEYS = Collections.synchronizedMap(new HashMap<>());
    private static final Set<Class<?>> NEVER = new HashSet<>(Arrays.asList(Param.class, Const.class,
            StaticRead.class, Unknown.class, Made.class));
    private static final Map<Class<?>, BiPredicate<Term, Integer>> BY_KIND = new HashMap<>();

    static {
        BY_KIND.put(Shared.class, EachKeys::shared);
        BY_KIND.put(FieldRead.class, (e, d) -> readsKeys(((FieldRead) e).getReceiver(), d + 1));
        BY_KIND.put(CallTo.class, (e, d) -> readsKeys(((CallTo) e).getReceiver(), d + 1)
                || ((CallTo) e).getArguments().stream().anyMatch(x -> readsKeys(x, d + 1)));
        BY_KIND.put(Operation.class, (e, d) -> readsKeys(((Operation) e).getLeft(), d + 1)
                || readsKeys(((Operation) e).getRight(), d + 1));
        BY_KIND.put(Joined.class, (e, d) -> ((Joined) e).getParts().stream().anyMatch(x -> readsKeys(x, d + 1)));
        BY_KIND.put(BodyRead.class, (e, d) -> readsKeys(((BodyRead) e).getName(), d + 1)
                || readsKeys(((BodyRead) e).getParent(), d + 1));
        BY_KIND.put(FirstItem.class, (e, d) -> readsKeys(((FirstItem) e).getOf(), d + 1));
        BY_KIND.put(LambdaOf.class, (e, d) -> ((LambdaOf) e).getCaptured().stream()
                .anyMatch(x -> readsKeys(x, d + 1)));
        BY_KIND.put(Collected.class, (e, d) -> readsKeys(((Collected) e).getElements(), d + 1));
        BY_KIND.put(Merge.class, EachKeys::merge);
    }

    private EachKeys() {
    }

    /** Forgets what each term was found to do. */
    public static void forget() {
        KEYS.clear();
    }

    /**
     * @return whether it reads each of the body's keys
     */
    public static boolean readsKeys(final Object o) {
        if (o instanceof Condition) {
            return readsKeys(((Condition) o).getLeft()) || readsKeys(((Condition) o).getRight());
        }
        return o instanceof Term && readsKeys((Term) o, 0);
    }

    /**
     * @param depth how deep in the term the search is
     * @return whether it reads each of the body's keys
     */
    public static boolean readsKeys(final Term e, final int depth) {
        if (e == null || depth > 200 || NEVER.contains(e.getClass())) {
            return false;
        }
        return e instanceof EachKey || remembered(e, depth);
    }

    private static boolean remembered(final Term e, final int depth) {
        final Boolean known = KEYS.get(e);
        if (known != null) {
            return known;
        }
        final boolean r = BY_KIND.getOrDefault(e.getClass(), (x, ignoredDepth) -> String.valueOf(x).contains("eachKey"))
                .test(e, depth);
        KEYS.put(e, r);
        return r;
    }

    private static boolean shared(final Term e, final int depth) {
        final Shared ref = (Shared) e;
        return readsKeys(ref.getOf(), depth + 1)
                || ref.getEnv() != null && ref.getEnv().values().stream().anyMatch(x -> readsKeys(x, depth + 1));
    }

    private static boolean merge(final Term e, final int depth) {
        final Merge ph = (Merge) e;
        return ph.getValues().stream().anyMatch(x -> readsKeys(x, depth + 1))
                || Branches.whenParts(ph).stream().anyMatch(w -> readsKeys(w, depth + 1));
    }
}
