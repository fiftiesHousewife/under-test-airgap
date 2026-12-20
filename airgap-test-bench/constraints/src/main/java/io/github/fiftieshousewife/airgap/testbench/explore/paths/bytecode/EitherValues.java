package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import java.util.Optional;

// Known values from one source, then another where the first knows nothing
final class EitherValues implements KnownValues {

    private final KnownValues first;
    private final KnownValues next;

    EitherValues(final KnownValues first, final KnownValues next) {
        this.first = first;
        this.next = next;
    }

    @Override
    public Optional<Expression> of(final CallOf call) {
        final Optional<Expression> known = first.of(call);
        return known.isPresent() ? known : next.of(call);
    }

    @Override
    public Optional<Expression> ofStatic(final StaticField field) {
        final Optional<Expression> known = first.ofStatic(field);
        return known.isPresent() ? known : next.ofStatic(field);
    }
}
