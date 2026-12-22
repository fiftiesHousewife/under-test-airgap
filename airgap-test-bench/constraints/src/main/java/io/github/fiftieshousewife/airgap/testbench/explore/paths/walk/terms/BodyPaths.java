package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The body's fields a term reads, as paths such as {@code charges[].amount}. */
public final class BodyPaths {

    private static final Map<Class<?>, Collecting> COLLECTED = new HashMap<>();
    private static final Map<Class<?>, Parenting> PARENTS = new HashMap<>();

    static {
        COLLECTED.put(BodyRead.class, BodyPaths::collectBody);
        COLLECTED.put(Shared.class, BodyPaths::collectShared);
        COLLECTED.put(FieldRead.class, (e, out, d) -> collect(((FieldRead) e).getReceiver(), out, d + 1));
        COLLECTED.put(CallTo.class, BodyPaths::collectCall);
        COLLECTED.put(Operation.class, BodyPaths::collectOperation);
        COLLECTED.put(Merge.class, BodyPaths::collectMerge);
        COLLECTED.put(FirstItem.class, (e, out, d) -> collect(((FirstItem) e).getOf(), out, d + 1));
        COLLECTED.put(Each.class, (e, out, d) -> {
            if (Each.isItem(e)) {
                collect(((Each) e).getOf(), out, d + 1);
            }
        });
        COLLECTED.put(Joined.class, (e, out, d) -> ((Joined) e).getParts().forEach(x -> collect(x, out, d + 1)));
        COLLECTED.put(Collected.class, (e, out, d) -> collect(((Collected) e).getElements(), out, d + 1));
        PARENTS.put(BodyRead.class, (e, ignoredDepth) -> path((BodyRead) e));
        PARENTS.put(FirstItem.class, BodyPaths::parentOfItem);
        PARENTS.put(Collected.class, (e, d) -> parentPath(((Collected) e).getElements(), d + 1));
        PARENTS.put(CallTo.class, BodyPaths::parentOfCall);
        PARENTS.put(Merge.class, BodyPaths::parentOfMerge);
    }

    private BodyPaths() {
    }

    /**
     * Adds the body's fields the term reads. Below the term itself each part gives the fields kept on it, found once
     * however often the part is shared.
     *
     * @param out the paths found so far, to which its own are added
     * @param depth how deep in the term the search is: 0 for the term asked about
     */
    public static void collect(final Term e, final Set<String> out, final int depth) {
        if (e == null) {
            return;
        }
        if (depth > 0) {
            out.addAll(e.fields());
            return;
        }
        COLLECTED.getOrDefault(e.getClass(), (ignoredTerm, ignoredOut, ignoredDepth) -> { }).add(e, out, depth);
    }

    /**
     * @param e a term, or null for none
     * @return whether it reads the body: one of its fields, or each of its keys
     */
    public static boolean mentionsBody(final Term e) {
        return e != null && (!e.fields().isEmpty() || e.readsEachKey());
    }

    /**
     * @return its path, with {@code ?} for a name only known at run time
     */
    public static String path(final BodyRead b) {
        final String name = b.getName() instanceof Const ? String.valueOf(((Const) b.getName()).getValue()) : "?";
        final String parent = parentPath(b.getParent(), 0);
        return parent == null ? name : parent + "." + name;
    }

    /**
     * @param e what a body read is read from
     * @param depth how deep in the term the search is
     * @return its path in the body, or null if it isn't the body's
     */
    public static String parentPath(final Term e, final int depth) {
        if (depth > 20 || e == null) {
            return null;
        }
        return PARENTS.getOrDefault(e.getClass(), (ignoredTerm, ignoredDepth) -> null).of(e, depth);
    }

    private static void collectBody(final Term e, final Set<String> out, final int depth) {
        out.add(path((BodyRead) e));
        collect(((BodyRead) e).getParent(), out, depth + 1);
    }

    private static void collectShared(final Term e, final Set<String> out, final int depth) {
        if (((Shared) e).getEnv() != null) {
            ((Shared) e).getEnv().values().forEach(x -> collect(x, out, depth + 1));
        }
    }

    private static void collectCall(final Term e, final Set<String> out, final int depth) {
        collect(((CallTo) e).getReceiver(), out, depth + 1);
        ((CallTo) e).getArguments().forEach(x -> collect(x, out, depth + 1));
    }

    private static void collectOperation(final Term e, final Set<String> out, final int depth) {
        collect(((Operation) e).getLeft(), out, depth + 1);
        collect(((Operation) e).getRight(), out, depth + 1);
    }

    private static void collectMerge(final Term e, final Set<String> out, final int depth) {
        ((Merge) e).getValues().forEach(x -> collect(x, out, depth + 1));
        Branches.whenParts((Merge) e).forEach(x -> collect(x, out, depth + 1));
    }

    private static String parentOfItem(final Term e, final int depth) {
        final String p = parentPath(((FirstItem) e).getOf(), depth + 1);
        return p == null ? null : p + "[]";
    }

    private static String parentOfCall(final Term e, final int depth) {
        final CallTo c = (CallTo) e;
        return c.getReceiver() != null && c.getArguments().isEmpty() ? parentPath(c.getReceiver(), depth + 1) : null;
    }

    private static String parentOfMerge(final Term e, final int depth) {
        return ((Merge) e).getValues().stream()
                .map(x -> parentPath(x, depth + 1))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private interface Collecting {
        void add(Term e, Set<String> out, int depth);
    }

    private interface Parenting {
        String of(Term e, int depth);
    }
}
