package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Pruned;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Sizes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.KnownValues;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// What a call returns: where it runs one method the class path holds, and the method's returned value is worth
// putting in (see WorthInlining), that value with its parameters replaced by the call's receiver and arguments, kept to
// Pruned's bound, as the spike of the explorer's core does. A method that returns the object it was called on, as a
// builder does, stays a call, so a chain of a builder's calls can still be read as one; and so does one whose value
// holds a part the analysis can't read, as a lookup's loop over an enum's values, so the method can be run instead
final class Returned implements KnownValues {

    private static final Parameter THIS = new Parameter(0);
    private final Summaries summaries;
    private final int depth;

    Returned(final Summaries summaries, final int depth) {
        this.summaries = summaries;
        this.depth = depth;
    }

    @Override
    public Optional<Expression> of(final CallOf call) {
        final List<Called> targets = summaries.targetsOf(new Called(call.getOwner(), call.getName(),
                call.getDescriptor()));
        if (targets.size() != 1 || "<init>".equals(call.getName())) {
            return Optional.empty();
        }
        return returnedBy(targets.get(0), call);
    }

    @Override
    public Optional<Expression> ofStatic(final StaticField field) {
        return summaries.staticValue(field);
    }

    private Optional<Expression> returnedBy(final Called target, final CallOf call) {
        final Expression returned;
        try {
            returned = summaries.of(target, depth + 1).getReturned();
        } catch (AnalyzerException unreadable) {
            return Optional.empty();
        }
        if (staysACall(returned)) {
            return Optional.empty();
        }
        final Expression actual = returned.with(Actuals.of(call));
        if (Sizes.exceeds(actual, Pruned.MOST_SIZE)) {
            summaries.limitReached(String.format(Locale.ROOT, "%s: returns a value of more than %d parts, pruned",
                    target, Pruned.MOST_SIZE));
        }
        return Optional.of(Pruned.bounded(actual));
    }

    private static boolean staysACall(final Expression returned) {
        return THIS.equals(returned) || !WorthInlining.of(returned)
                || Parts.within(returned).stream().anyMatch(Unknown.class::isInstance);
    }
}
