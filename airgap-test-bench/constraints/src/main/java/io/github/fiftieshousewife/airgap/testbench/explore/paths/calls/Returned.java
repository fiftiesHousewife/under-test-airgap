package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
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

// What a call returns: where it runs one method the class path holds, that method's returned value with its
// parameters replaced by the call's receiver and arguments. A method that returns the object it was called on, as a
// builder does, stays a call, so a chain of a builder's calls can still be read as one; and so does one whose value
// holds a part the analysis can't read, as a lookup's loop over an enum's values, so the method can be run instead.
// A returned value larger than an expression a method keeps, before or after its parameters are replaced, stays a call
// too, and the limit is kept: a value built from calls that each return a larger one would grow without end. A call
// inside more than three calls' returned values stays a call, as each level read again for every caller multiplies
final class Returned implements KnownValues {

    static final int MOST_SIZE = 150;
    static final int MOST_INLINED = 3;
    private static final Parameter THIS = new Parameter(0);
    private final Summaries summaries;
    private final int depth;
    private final int inlined;

    Returned(final Summaries summaries, final int depth, final int inlined) {
        this.summaries = summaries;
        this.depth = depth;
        this.inlined = inlined;
    }

    @Override
    public Optional<Expression> of(final CallOf call) {
        final List<Called> targets = summaries.targetsOf(new Called(call.getOwner(), call.getName(),
                call.getDescriptor()));
        if (targets.size() != 1 || "<init>".equals(call.getName()) || inlined >= MOST_INLINED) {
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
        if (staysACall(target, returned)) {
            return Optional.empty();
        }
        final Expression actual = returned.with(Actuals.of(call, summaries.knownValues(depth + 1, inlined + 1)));
        return isTooLarge(target, actual) ? Optional.empty() : Optional.of(actual);
    }

    private boolean staysACall(final Called target, final Expression returned) {
        return THIS.equals(returned) || isTooLarge(target, returned)
                || Parts.within(returned).stream().anyMatch(Unknown.class::isInstance);
    }

    private boolean isTooLarge(final Called target, final Expression value) {
        if (value.size() <= MOST_SIZE) {
            return false;
        }
        summaries.limitReached(String.format(Locale.ROOT, "%s: returns a value of more than %d parts, kept as a call",
                target, MOST_SIZE));
        return true;
    }
}
