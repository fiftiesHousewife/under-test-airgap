package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.InCaller;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.Map;

/**
 * Puts a condition a called method holds into the terms of the method that called it, the call's arguments in place
 * of its parameters, with the substitution path reading uses, so a call of a JSON reader on the body reads there as
 * the body's field. The calls a substitution follows are read by the handler's call graph, as its path reading was.
 * Each term is kept whole, with no limit on its size: path reading's limit is for its rules files. Each caller is set
 * up once.
 */
public final class Translating implements InCaller {

    private final Walker walker;
    private final MethodRef handler;
    private final Map<MethodRef, MethodWalk> callers = new HashMap<>();

    /** Puts conditions into the terms of callers under the handler, with the walker's classes, limits and summaries. */
    public Translating(final Walker walker, final MethodRef handler) {
        this.walker = walker;
        this.handler = handler;
    }

    @Override
    public Condition inCaller(final MethodRef caller, final Map<Integer, Term> actuals, final Condition c) {
        return walker.summaries.byGraphOf(handler, () -> walkOf(caller).substitution.condition(c, actuals));
    }

    @Override
    public Term termInCaller(final MethodRef caller, final Map<Integer, Term> actuals, final Term t) {
        return walker.summaries.byGraphOf(handler, () -> walkOf(caller).substitution.subst(t, actuals));
    }

    private MethodWalk walkOf(final MethodRef caller) {
        return callers.computeIfAbsent(caller, Translating.this::keptWhole);
    }

    private MethodWalk keptWhole(final MethodRef m) {
        final MethodWalk w = new MethodWalk(walker,
                new MethodWalk.Walked(m.getOwner(), walker.method(m.getOwner(), m.getName(), m.getDesc())), 1);
        w.substitution.keepingWhole();
        return w;
    }
}
