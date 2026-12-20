package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the terms share: their hash, kept as the spike made it so the texts that show it stay the same, and the terms
 * each is made of.
 */
public final class Terms {

    private static final int DEEPEST = 30;

    private Terms() {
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
     *     and an operation's sides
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
            return ((Merge) e).getValues();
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
}
