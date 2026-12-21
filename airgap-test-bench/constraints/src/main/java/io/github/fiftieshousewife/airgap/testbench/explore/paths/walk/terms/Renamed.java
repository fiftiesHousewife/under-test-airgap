package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Map;

/** A callee's term in its caller: each of the callee's parameters replaced by what the caller passed. */
public final class Renamed {

    private static final int DEEPEST = 400;

    private Renamed() {
    }

    /**
     * @param e a callee's term
     * @param env what the caller passed, by the callee's parameter slot
     * @param depth how deep in the term the change is
     * @return the term as the caller has it
     */
    public static Term rename(final Term e, final Map<Integer, Term> env, final int depth) {
        if (e == null || depth > DEEPEST) {
            return e;
        }
        if (e instanceof Param) {
            return env.getOrDefault(((Param) e).getSlot(), new Unknown("arg" + ((Param) e).getSlot()));
        }
        if (e instanceof Shared) {
            return rename(((Shared) e).whole(), env, depth + 1);
        }
        return Terms.interned(e.withParts(x -> rename(x, env, depth + 1)));
    }
}
