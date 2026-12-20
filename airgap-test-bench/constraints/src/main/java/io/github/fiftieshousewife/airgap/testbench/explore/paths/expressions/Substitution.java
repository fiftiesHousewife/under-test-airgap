package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

/**
 * Where a called method's expressions are put in its caller's terms: the value each of its parameters has where it is
 * called, and what each call becomes once its receiver and arguments are the caller's, such as a loop over a
 * parameter that turns out to be a JSON array.
 */
@FunctionalInterface
public interface Substitution {

    /**
     * @param parameter one of the called method's parameters
     * @return its value where the method is called
     */
    Expression of(Parameter parameter);

    /**
     * @param call a call, its receiver and arguments already in the caller's terms
     * @return what the call is in the caller's terms; the call as it is, unless a substitution knows more
     */
    default Expression called(final CallOf call) {
        return call;
    }
}
