package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * What each term became with the arguments in hand, as terms are shared and the same one is met again through each
 * term that holds it; forgotten when the arguments change. Kept by the term itself, not an equal one, and only while
 * the same arguments are in hand once the term is done, as a term substituted may substitute others with other ones.
 */
public final class KeptSubstitutions {

    private Map<Term, Term> done = new IdentityHashMap<>();
    private Map<Integer, Term> doneFor;

    /**
     * @param e the term to substitute
     * @param actual the arguments, by parameter slot
     * @param substitute how the term is substituted when it hasn't been with these arguments
     * @return what the term became
     */
    public Term of(final Term e, final Map<Integer, Term> actual, final UnaryOperator<Term> substitute) {
        inHand(actual);
        final Term before = done.get(e);
        if (before != null) {
            return before;
        }
        final Term out = substitute.apply(e);
        if (e != null && out != null && actual == doneFor) {
            done.put(e, out);
        }
        return out;
    }

    private void inHand(final Map<Integer, Term> actual) {
        if (actual != doneFor) {
            done = done.isEmpty() ? done : new IdentityHashMap<>();
            doneFor = actual;
        }
    }
}
