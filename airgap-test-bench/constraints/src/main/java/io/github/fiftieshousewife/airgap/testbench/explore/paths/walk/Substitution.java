package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.JsonMaps;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.EachKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Compacted;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.KeptSubstitutions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Pruning;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Sizes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

// A callee's terms with the caller's arguments put in place of its parameters, kept small enough to carry on; each
// shared term substituted once for the same arguments (see KeptSubstitutions)
final class Substitution {

    private final Map<Class<?>, BiFunction<Term, Map<Integer, Term>, Term>> byKind = new HashMap<>();
    private final KeptSubstitutions kept = new KeptSubstitutions();

    Substitution(final MethodWalk w) {
        byKind.put(Param.class, Substitution::parameter);
        byKind.put(Shared.class, (e, a) -> ((Shared) e).in(a));
        byKind.put(FieldRead.class, (e, a) -> w.fields.substituted((FieldRead) e, a));
        byKind.put(CallTo.class, (e, a) -> call((CallTo) e, a));
        byKind.put(LambdaOf.class, (e, a) -> lambda((LambdaOf) e, a));
        byKind.put(Collected.class, this::collected);
        byKind.put(EachKey.class, (e, a) -> new EachKey(subst(((EachKey) e).getOf(), a)));
        byKind.put(BodyRead.class, (e, a) -> bodyRead((BodyRead) e, a));
        byKind.put(FirstItem.class, (e, a) -> new FirstItem(subst(((FirstItem) e).getOf(), a)));
        byKind.put(Operation.class, (e, a) -> operation((Operation) e, a));
        byKind.put(Merge.class, (e, a) -> new MergeSubstitution(this, a).of((Merge) e));
        byKind.put(Joined.class, this::joined);
    }

    // Interned before it is measured, so a term met before keeps the size counted on it then
    Term subst(final Term e, final Map<Integer, Term> actual) {
        return kept.of(e, actual, x -> substitutedSmall(x, actual));
    }

    private Term substitutedSmall(final Term e, final Map<Integer, Term> actual) {
        final Term out = Terms.interned(substituted(e, actual));
        return isSmall(out) ? out : out.cutDown(large -> Terms.interned(smaller(large)));
    }

    Condition condition(final Condition c, final Map<Integer, Term> actual) {
        return c.on(subst(c.getLeft(), actual), subst(c.getRight(), actual));
    }

    Site site(final Site s, final Map<Integer, Term> actual) {
        return s.toBuilder()
                .code(subst(s.getCode(), actual))
                .arguments(Branches.each(s.getArguments(), x -> subst(x, actual)))
                .build();
    }

    private Term substituted(final Term e, final Map<Integer, Term> actual) {
        if (e == null) {
            return null;
        }
        final BiFunction<Term, Map<Integer, Term>, Term> kind = byKind.get(e.getClass());
        return kind == null ? e : kind.apply(e, actual);
    }

    private static boolean isSmall(final Term out) {
        return out == null || out instanceof Param || out instanceof Const || fits(out);
    }

    private static boolean fits(final Term t) {
        return Sizes.fits(t, Sizes.MOST_NODES);
    }

    private static Term smaller(final Term large) {
        final Term compacted = Compacted.compact(large, 0);
        if (fits(compacted)) {
            return compacted;
        }
        final Term plain = Branches.withoutBranches(compacted, 0);
        return fits(plain) ? plain : Pruning.pruned(plain, Sizes.MOST_NODES, 0);
    }

    private Term call(final CallTo c, final Map<Integer, Term> actual) {
        final Term recv = subst(c.getReceiver(), actual);
        final Term element = CallValues.elementOf(recv, c.getName());
        if (element != null) {
            return element;
        }
        final List<Term> args = Branches.each(c.getArguments(), x -> subst(x, actual));
        final Term read = JsonMaps.read(recv, c.getName(), args);
        if (read != null) {
            return read;
        }
        return recv == c.getReceiver() && args == c.getArguments()
                ? c
                : c.toBuilder().receiver(recv).arguments(args).build();
    }

    private static Term parameter(final Term e, final Map<Integer, Term> actual) {
        final int slot = ((Param) e).getSlot();
        return actual.getOrDefault(slot, new Unknown("arg" + slot));
    }

    private Term collected(final Term e, final Map<Integer, Term> actual) {
        final Term elements = subst(((Collected) e).getElements(), actual);
        return elements == ((Collected) e).getElements() ? e : new Collected(((Collected) e).getMade(), elements);
    }

    private Term joined(final Term e, final Map<Integer, Term> actual) {
        final List<Term> parts = Branches.each(((Joined) e).getParts(), x -> subst(x, actual));
        return parts == ((Joined) e).getParts() ? e : new Joined(((Joined) e).getRecipe(), parts);
    }

    private Term lambda(final LambdaOf l, final Map<Integer, Term> actual) {
        return LambdaOf.builder()
                .owner(l.getOwner())
                .name(l.getName())
                .descriptor(l.getDescriptor())
                .isStatic(l.isStatic())
                .captured(Branches.each(l.getCaptured(), x -> subst(x, actual)))
                .build();
    }

    private Term bodyRead(final BodyRead b, final Map<Integer, Term> actual) {
        return new BodyRead(subst(b.getName(), actual), subst(b.getParent(), actual), b.getHow());
    }

    private Term operation(final Operation o, final Map<Integer, Term> actual) {
        return new Operation(o.getOperator(), subst(o.getLeft(), actual), subst(o.getRight(), actual));
    }
}
