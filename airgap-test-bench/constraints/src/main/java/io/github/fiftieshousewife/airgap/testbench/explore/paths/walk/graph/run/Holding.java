package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

// Whether a condition holds: TRUE or FALSE where a comparison with null its terms decide alone, as something made or
// constructed, a lambda, a collection built, a text joined or a constant other than null is never null; else the body's
// evaluation gives, an exception leaving it undecided. A call on a repository the judge can't decide is answered with
// the rows a request found
final class Holding {

    private static final List<Class<? extends Term>> MADE = Arrays.asList(Made.class, LambdaOf.class,
            Collected.class, Joined.class);

    private Holding() {
    }

    // Where the judge leaves it undecided and it calls a repository, judged again with what each such call found
    static Object held(final Condition c, final Function<Condition, Object> holds, final RowsFound found) {
        final Object judged = heldAsIs(c, holds);
        final Condition stubbed = judged instanceof Boolean ? c : RepositoryAnswers.answered(c, found);
        return stubbed == c ? judged : heldAsIs(stubbed, holds);
    }

    private static Object heldAsIs(final Condition c, final Function<Condition, Object> holds) {
        final Optional<Boolean> known = c == null ? Optional.empty() : decided(c);
        if (known.isPresent()) {
            return known.get();
        }
        try {
            return holds.apply(c);
        } catch (RuntimeException undecided) {
            return undecided;
        }
    }

    private static Optional<Boolean> decided(final Condition c) {
        final boolean equal = "==".equals(c.getOperator());
        final boolean withNull = isNull(c.getRight()) && (equal || "!=".equals(c.getOperator()));
        return withNull && isMade(c.getLeft()) ? Optional.of(!equal) : Optional.empty();
    }

    private static boolean isNull(final Term t) {
        return t instanceof Const && ((Const) t).getValue() == null;
    }

    private static boolean isMade(final Term term) {
        final Term t = term instanceof Shared ? ((Shared) term).whole() : term;
        return MADE.stream().anyMatch(k -> k.isInstance(t)) || isConstructed(t) || t instanceof Const && !isNull(t);
    }

    private static boolean isConstructed(final Term t) {
        return t instanceof CallTo && "<init>".equals(((CallTo) t).getName());
    }
}
