package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

// An expression that reads no parameter and is built from no other: one part, the same wherever its method is called
interface Fixed extends Expression {

    @Override
    default int size() {
        return 1;
    }

    @Override
    default boolean readsParameters() {
        return false;
    }

    @Override
    default Expression substituted(final Substitution actual) {
        return this;
    }
}
