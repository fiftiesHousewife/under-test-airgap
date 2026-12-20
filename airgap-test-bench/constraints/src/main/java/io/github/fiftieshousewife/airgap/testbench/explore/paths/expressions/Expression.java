package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

/**
 * A value in a method's bytecode, as an expression over the method's parameters: a parameter, a constant, a field, a
 * call, an object made, arithmetic, or one of several values that branches merge. Its text is how it is shown in the
 * explorer's log.
 */
public interface Expression {

    /** @return how many expressions this one is built from, itself included: a bound on the work it takes to use it */
    int size();

    /**
     * @param actual the value each parameter has where the method is called
     * @return this expression with each parameter replaced by its value; itself, if it reads none
     */
    default Expression with(final Substitution actual) {
        return readsParameters() ? substituted(actual) : this;
    }

    /**
     * @param actual the value each parameter has where the method is called
     * @return this expression, which reads a parameter, with each parameter replaced by its value
     */
    Expression substituted(Substitution actual);

    /**
     * @return whether any of the method's parameters is part of this expression; one with none is its own value
     *     wherever its method is called
     */
    boolean readsParameters();
}
