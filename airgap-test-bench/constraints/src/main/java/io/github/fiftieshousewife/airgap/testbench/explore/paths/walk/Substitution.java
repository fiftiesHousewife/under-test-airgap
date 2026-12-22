package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.JsonMaps;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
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

// A callee's terms with the caller's arguments put in place of its parameters, kept small enough to carry on, or kept
// whole where the graph's run puts its gates into a caller's terms; each shared term substituted once for the same
// arguments (see KeptSubstitutions)
final class Substitution {

    private static final int SMALL_PART = 5;
    private final Map<Class<?>, BiFunction<Term, Map<Integer, Term>, Term>> byKind = new HashMap<>();
    private final KeptSubstitutions kept = new KeptSubstitutions();
    private final MethodWalk w;
    private boolean whole;

    Substitution(final MethodWalk w) {
        this.w = w;
        byKind.put(Param.class, Substitution::parameter);
        byKind.put(Shared.class, (e, a) -> ((Shared) e).in(a));
        byKind.put(FieldRead.class, (e, a) -> w.fields.substituted((FieldRead) e, a));
        byKind.put(CallTo.class, (e, a) -> call((CallTo) e, a));
        byKind.put(Merge.class, (e, a) -> new MergeSubstitution(this, w.evaluation, a).of((Merge) e));
        byKind.put(Collected.class, (e, a) -> collected((Collected) e, a, w.evaluation));
        byKind.put(Each.class, (e, a) -> Each.isItem(e) ? ((Each) e).over(subst(((Each) e).getOf(), a))
                : e.withParts(x -> subst(x, a)));
    }

    // From here on no term is limited in size: none is compacted, loses a merge's conditions or is cut
    void keepingWhole() {
        whole = true;
    }

    boolean isWhole() {
        return whole;
    }

    // Interned before it is measured, so a term met before keeps the size counted on it then
    Term subst(final Term e, final Map<Integer, Term> actual) {
        return kept.of(e, actual, x -> substitutedSmall(x, actual));
    }

    private Term substitutedSmall(final Term e, final Map<Integer, Term> actual) {
        final Term out = Terms.interned(substituted(e, actual));
        return whole || isSmall(out) ? out : out.cutDown(large -> Terms.interned(smaller(large)));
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
        return kind == null ? e.withParts(x -> subst(x, actual)) : kind.apply(e, actual);
    }

    // A collection's elements are each added under their conditions, which are kept even on one element left
    private Term collected(final Collected c, final Map<Integer, Term> actual, final Evaluation evaluation) {
        return c.getElements() instanceof Merge
                ? new Collected(c.getMade(), new MergeSubstitution(this, evaluation, actual)
                        .elements((Merge) c.getElements()))
                : c.withParts(x -> subst(x, actual));
    }

    int room() {
        return w.g.limits.getTermSize();
    }

    void tooLarge(final String lost) {
        w.reached("termSize", room(), lost);
    }

    private boolean isSmall(final Term out) {
        return out == null || out instanceof Param || out instanceof Const || Sizes.fits(out, room());
    }

    // Shared parts first; then, telling of it, the conditions of the large merges dropped, the small ones' kept, as
    // a status chosen by one body field is; then every merge's conditions; and then the largest parts cut
    private Term smaller(final Term large) {
        final Term compacted = Compacted.compact(large, 0);
        if (Sizes.fits(compacted, room())) {
            return compacted;
        }
        final int small = room() / SMALL_PART;
        final Term fewer = Branches.withoutBranches(compacted, m -> Sizes.fits(m, small), 0);
        if (Sizes.fits(fewer, room())) {
            tooLarge("a value put into a caller lost the conditions of its large merges");
            return fewer;
        }
        final Term plain = Branches.withoutBranches(fewer, ignored -> false, 0);
        if (Sizes.fits(plain, room())) {
            tooLarge("a value put into a caller lost its conditions");
            return plain;
        }
        tooLarge("a value put into a caller was cut, its largest parts unknown");
        return Pruning.pruned(plain, room(), 0);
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
}
