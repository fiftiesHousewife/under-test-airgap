package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import java.util.Optional;

/**
 * Values the analysis knows more of than one method shows: what a call returns, in the caller's terms, and what a
 * static field holds once its class is initialised. {@link #NONE} leaves each as it is.
 */
@FunctionalInterface
public interface KnownValues {

    KnownValues NONE = ignored -> Optional.empty();

    /**
     * @param call the call, its receiver and arguments in the caller's terms
     * @return what it returns, if that is known
     */
    Optional<Expression> of(CallOf call);

    /**
     * @param next what to ask where this knows nothing of the call
     * @return this, then the next
     */
    default KnownValues or(final KnownValues next) {
        return new EitherValues(this, next);
    }

    /**
     * @param field a static field the method reads
     * @return what its class's static initialiser stores in it, if that is known
     */
    default Optional<Expression> ofStatic(final StaticField field) {
        return Optional.empty();
    }
}
