package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Whether a condition can be judged with no application running: it reads the request, and holds nothing but what
 * {@link LibraryTerms} computes from the request's own parameters. The handler's own object, parameter 0, and anything
 * read from it need the application.
 */
public final class Offline {

    private Offline() {
    }

    /**
     * @param isApplication whether a class, by its internal name, is the application's own
     * @return whether it reads the request and holds only what can be judged with no application running
     */
    public static boolean decides(final Condition c, final Predicate<String> isApplication) {
        return readsRequest(c) && !blocking(c, isApplication).isPresent();
    }

    /**
     * @param isApplication whether a class, by its internal name, is the application's own
     * @return the first part of it that only the application running could judge, if there is one
     */
    public static Optional<Term> blocking(final Condition c, final Predicate<String> isApplication) {
        final LibraryTerms terms = new LibraryTerms(isApplication, slot -> slot != 0);
        return Stream.of(c.getLeft(), c.getRight())
                .map(terms::firstOutside)
                .filter(Objects::nonNull)
                .findFirst();
    }

    private static boolean readsRequest(final Condition c) {
        return BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight())
                || Receivers.onParameters(c.getLeft(), 0) || Receivers.onParameters(c.getRight(), 0);
    }
}
