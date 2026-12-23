package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Arrays;
import java.util.Collections;
import java.io.Serializable;
import java.lang.ref.WeakReference;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the terms share: their hash, kept as the spike made it so the texts that show it stay the same, the terms
 * each is made of, and one object for each set of equal terms.
 */
public final class Terms {

    private static final int DEEPEST = 30;
    private static final int DEEPEST_TEXT = 12;
    private static final Map<Object, WeakReference<Object>> MADE_ONCE = new WeakHashMap<>();

    private Terms() {
    }

    /**
     * Equal terms or conditions made as one object, so comparing them stops at the first step and what each keeps
     * once counted is shared: the walk makes many equal copies as it substitutes arguments, and so does a file.
     *
     * @return the one made earlier that equals it, or itself
     */
    @SuppressWarnings("unchecked")
    public static <T extends Serializable> T interned(final T e) {
        if (e == null) {
            return null;
        }
        synchronized (MADE_ONCE) {
            final WeakReference<Object> kept = MADE_ONCE.get(e);
            final Object found = kept == null ? null : kept.get();
            if (found != null) {
                return (T) found;
            }
            MADE_ONCE.put(e, new WeakReference<>(e));
            return e;
        }
    }

    /**
     * @param parts a term's parts, in order
     * @return the hash a record of those parts has
     */
    public static int hashOf(final Object... parts) {
        int hash = 0;
        for (final Object part : parts) {
            hash = 31 * hash + Objects.hashCode(part);
        }
        return hash;
    }

    /**
     * @param owner a class's internal name
     * @return its simple name, after the last slash
     */
    public static String simple(final String owner) {
        return owner.substring(owner.lastIndexOf('/') + 1);
    }

    /** @return each term within the one given, itself first, to a depth of 30, each once however shared */
    public static Stream<Term> within(final Term e) {
        final Stream.Builder<Term> out = Stream.builder();
        new Visit(out).visit(e, 0);
        return out.build();
    }

    /**
     * @return the terms the one given is made of: a call's receiver and arguments, a field's object, a merge's values
     *     and the sides of the conditions each is taken under, and an operation's sides
     */
    public static List<Term> parts(final Term e) {
        if (e instanceof CallTo) {
            return Stream.concat(Stream.of(((CallTo) e).getReceiver()), ((CallTo) e).getArguments().stream())
                    .collect(Collectors.toList());
        }
        if (e instanceof FieldRead) {
            return Collections.singletonList(((FieldRead) e).getReceiver());
        }
        if (e instanceof Merge) {
            return Stream.concat(((Merge) e).getValues().stream(), Branches.whenParts((Merge) e).stream())
                    .collect(Collectors.toList());
        }
        return e instanceof Operation
                ? Arrays.asList(((Operation) e).getLeft(), ((Operation) e).getRight())
                : Collections.emptyList();
    }

    // One walk through a term, keeping the terms it has met
    private static final class Visit {

        private final Set<Term> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Stream.Builder<Term> out;

        Visit(final Stream.Builder<Term> out) {
            this.out = out;
        }

        void visit(final Term e, final int depth) {
            if (e == null || depth > DEEPEST || !seen.add(e)) {
                return;
            }
            out.add(e);
            parts(e).forEach(x -> visit(x, depth + 1));
        }
    }

    /** @return the text constants the term holds, to twelve calls deep */
    public static List<String> texts(final Term e) {
        return textsIn(e, 0).collect(Collectors.toList());
    }

    private static Stream<String> textsIn(final Term e, final int d) {
        if (e == null || d > DEEPEST_TEXT) {
            return Stream.empty();
        }
        if (e instanceof Const) {
            final Object v = ((Const) e).getValue();
            return v instanceof String ? Stream.of((String) v) : Stream.empty();
        }
        return parts(e).stream()
                .flatMap(x -> textsIn(x, d + 1));
    }
}
