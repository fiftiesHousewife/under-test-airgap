package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.LambdaArguments;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Lambdas;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.DeferredCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Receivers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// A callee's paths and calls of its parameters carried into the caller, with the caller's arguments in place and the
// ways the call is reached before them; a lambda is run where it is called
final class Lifting {

    private static final int MOST_DEFERRED = 200;

    private final MethodWalk w;

    Lifting(final MethodWalk w) {
        this.w = w;
    }

    void lambda(final int i, final InvokeDynamicInsnNode indy) {
        final Handle h = Lambdas.handleOf(indy);
        final LambdaUse use = new LambdaUse(w);
        if (h == null || !w.g.classes.names().contains(h.getOwner()) || use.isPassedOn(i, h)) {
            return;
        }
        final Map<Integer, Term> actual = w.values.actuals(i, indy.desc, true);
        use.itemOf(i, h).ifPresent(item -> actual.put((Type.getArgumentsAndReturnSizes(indy.desc) >> 2) - 1, item));
        final MethodSummary s = w.called(new MethodRef(h.getOwner(), h.getName(), h.getDesc()))
                .through(w.place(i));
        final List<Condition> extra = use.after(i);
        lift(s, actual, () -> withExtra(w.reaching.reach(i), extra));
    }

    boolean functional(final int i, final MethodInsnNode mi) {
        final List<Term> as = w.values.args(i, mi.desc);
        final Term recv = w.values.top(i, as.size());
        if (recv instanceof LambdaOf) {
            runLambda(w.reaching.reach(i), (LambdaOf) recv, as);
            return true;
        }
        if (!Receivers.onParameters(recv, 0) || !LambdaUse.mayRunALambda(mi.owner)) {
            return false;
        }
        w.reaching.reach(i)
                .stream()
                .limit(2)
                .map(conj -> deferred(recv, mi.desc, as).conditions(conj).build())
                .collect(Collectors.toList())
                .forEach(w.deferred::add);
        return !w.g.classes.names().contains(mi.owner);
    }

    void lift(final MethodSummary callee, final Map<Integer, Term> actual,
            final Supplier<List<List<Condition>>> before) {
        if (!callee.getDeferred().isEmpty()) {
            before.get()
                    .stream()
                    .limit(2)
                    .collect(Collectors.toList())
                    .forEach(conj -> resolveDeferred(callee.getDeferred(), actual, conj));
        }
        if (callee.getPaths().isEmpty()) {
            return;
        }
        for (final List<Condition> conj : before.get()) {
            if (!liftAll(conj, callee.getPaths(), actual)) {
                return;
            }
        }
    }

    private static DeferredCall.DeferredCallBuilder deferred(final Term target, final String desc,
            final List<Term> as) {
        return DeferredCall.builder().target(target).descriptor(desc).arguments(as);
    }

    private void runLambda(final List<List<Condition>> before, final LambdaOf lam, final List<Term> callArgs) {
        if (!w.g.classes.names().contains(lam.getOwner())) {
            return;
        }
        final Map<Integer, Term> actual = LambdaArguments.of(lam, callArgs);
        final MethodRef run = new MethodRef(lam.getOwner(), lam.getName(), lam.getDescriptor());
        final MethodSummary s = w.called(run);
        for (final List<Condition> conj : before) {
            if (!liftAll(conj, s.getPaths(), actual)) {
                return;
            }
            resolveDeferred(s.getDeferred(), actual, conj);
        }
    }

    private boolean liftAll(final List<Condition> conj, final List<PathTo> callee, final Map<Integer, Term> actual) {
        for (final PathTo p : callee) {
            if (w.paths.size() >= Walker.MOST_PATHS) {
                w.g.summaries.bounds().reached(w.ref(), String.format(Locale.ROOT,
                        "stopped at %d paths while adding a call's paths", Walker.MOST_PATHS));
                return false;
            }
            final List<Condition> conds = new ArrayList<>(conj);
            p.getConditions().forEach(c -> conds.add(w.substitution.condition(c, actual)));
            w.sites.add(new PathTo(conds, w.substitution.site(p.getSite(), actual)));
        }
        return true;
    }

    private void resolveDeferred(final List<DeferredCall> calls, final Map<Integer, Term> actual,
            final List<Condition> conj) {
        for (final DeferredCall d : calls) {
            final Term target = w.substitution.subst(d.getTarget(), actual);
            final List<Term> as = Branches.each(d.getArguments(), x -> w.substitution.subst(x, actual));
            final List<Condition> conds = new ArrayList<>(conj);
            d.getConditions().forEach(c -> conds.add(w.substitution.condition(c, actual)));
            if (target instanceof LambdaOf) {
                runLambda(Collections.singletonList(conds), (LambdaOf) target, as);
            } else if (Receivers.onParameters(target, 0) && w.deferred.size() < MOST_DEFERRED) {
                w.deferred.add(deferred(target, d.getDescriptor(), as).conditions(conds).build());
            }
        }
    }

    private static List<List<Condition>> withExtra(final List<List<Condition>> ways, final List<Condition> extra) {
        return ways.stream()
                .map(conj -> {
                    final List<Condition> all = new ArrayList<>(conj);
                    all.addAll(extra);
                    return all;
                })
                .collect(Collectors.toList());
    }
}
