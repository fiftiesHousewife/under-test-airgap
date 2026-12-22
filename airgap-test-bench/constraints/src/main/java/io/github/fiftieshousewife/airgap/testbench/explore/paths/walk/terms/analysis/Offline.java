package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Whether a condition can be judged with no application running: it holds nothing but what {@link LibraryTerms}
 * computes from the request's own parameters and constants, and it reads the request or reads no state. A call with no
 * receiver and no argument computes nothing from what it is given: it reads the machine's or a library's own state,
 * such as the logged-in user or the clock, which only the running application holds. A condition on the rows a request
 * found, as a repository call answered from them leaves it, is judged so. The handler's own object, parameter 0, and
 * anything read from it need the application.
 */
public final class Offline {

    private Offline() {
    }

    /**
     * @param isApplication whether a class, by its internal name, is the application's own
     * @return whether it holds only what can be judged with no application running
     */
    public static boolean decides(final Condition c, final Predicate<String> isApplication) {
        return !blocking(c, isApplication).isPresent() && (readsParameters(c) || !readsState(c));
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

    /**
     * @return whether it reads the request: a field of the body, or a parameter of the handler after its own object,
     *     once each call on an object the application built is expanded into what it reads
     */
    public static boolean readsRequest(final Condition c) {
        return BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight())
                || Stream.of(c.getLeft(), c.getRight())
                        .filter(Objects::nonNull)
                        .flatMap(Terms::within)
                        .anyMatch(t -> t instanceof Param && ((Param) t).getSlot() > 0);
    }

    private static boolean readsParameters(final Condition c) {
        return BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight())
                || Receivers.onParameters(c.getLeft(), 0) || Receivers.onParameters(c.getRight(), 0);
    }

    private static boolean readsState(final Condition c) {
        final Set<Term> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        final Deque<Term> todo = new ArrayDeque<>();
        Stream.of(c.getLeft(), c.getRight()).filter(Objects::nonNull).forEach(todo::push);
        while (!todo.isEmpty()) {
            final Term t = todo.pop();
            if (seen.add(t) && isStateRead(t)) {
                return true;
            }
            Terms.parts(t).stream().filter(Objects::nonNull).forEach(todo::push);
        }
        return false;
    }

    private static boolean isStateRead(final Term t) {
        return t instanceof CallTo && ((CallTo) t).getReceiver() == null && ((CallTo) t).getArguments().isEmpty();
    }
}
