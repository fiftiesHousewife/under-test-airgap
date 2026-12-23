package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// A field read on an object, followed to what the constructor or builder that made it stored in the field
final class Fields {

    private final MethodWalk w;
    private int following;

    Fields(final MethodWalk w) {
        this.w = w;
    }

    Term substituted(final FieldRead field, final Map<Integer, Term> actual) {
        if (field.getReceiver().equals(MethodWalk.THIS) && actual.containsKey(0)) {
            final Term self = actual.get(0);
            return self.equals(MethodWalk.THIS)
                    ? ownField(field.getField(), self)
                    : resolve(field.getField(), self);
        }
        return resolve(field.getField(), w.substitution.subst(field.getReceiver(), actual));
    }

    Term constantOf(final Term recv, final String field) {
        if (!(recv instanceof StaticRead)) {
            return null;
        }
        return w.g.constants().of(((StaticRead) recv).getOwner(), ((StaticRead) recv).getField(), field);
    }

    Term ownField(final String f, final Term recv) {
        if (recv.equals(MethodWalk.THIS) && !w.isStatic() && w.storedSoFar.containsKey(f)) {
            return w.storedSoFar.get(f);
        }
        return new FieldRead(f, recv);
    }

    Term resolve(final String f, final Term recv) {
        return w.g.summaries.fieldValue(new FieldRead(f, recv), () -> resolve(f, recv, 0));
    }

    private Term resolve(final String f, final Term recv, final int hops) {
        final Term known = constantOf(recv, f);
        if (known != null) {
            return known;
        }
        if (recv instanceof Merge && withinHops(hops)) {
            return eachBranch(f, (Merge) recv, hops);
        }
        return isOurCall(recv, hops) ? viaCall(f, (CallTo) recv, hops) : new FieldRead(f, recv);
    }

    // The field of each value, under the conditions that value is taken: those of values whose fields are the same
    // are joined
    private Term eachBranch(final String f, final Merge recv, final int hops) {
        final List<Term> xs = recv.getValues()
                .stream()
                .map(x -> resolve(f, x, hops + 1))
                .collect(Collectors.toList());
        return Merge.of(xs, recv.getWhen());
    }

    private boolean isOurCall(final Term recv, final int hops) {
        return recv instanceof CallTo && w.g.classes.names().contains(((CallTo) recv).getOwner()) && withinHops(hops);
    }

    private Term viaCall(final String f, final CallTo c, final int hops) {
        final MethodSummary s = onlyTarget(c);
        if (!s.isReturnsThis() && !"<init>".equals(c.getName())) {
            return throughFactory(f, c, hops);
        }
        if (keeps(s, f)) {
            return stored(s.getStores().get(f), c, f);
        }
        return s.isReturnsThis() ? throughReceiver(f, c, hops) : new FieldRead(f, c);
    }

    private Term throughReceiver(final String f, final CallTo c, final int hops) {
        return c.getReceiver() != null ? resolve(f, c.getReceiver(), hops + 1) : new FieldRead(f, c);
    }

    private MethodSummary onlyTarget(final CallTo c) {
        final List<MethodRef> ts = w.g.dispatch.targets(c.getOwner(), c.getName(), c.getDescriptor());
        return ts.size() == 1 ? w.called(ts.get(0)) : MethodSummary.EMPTY;
    }

    // A field of what a call returns, read in the called method's terms, through what it made, a branch point or
    // another call, then given the call's arguments: only that value is substituted, as the object's others may be
    // large. Each substitution may follow another call's field, so how many are followed inside each other is bounded
    private Term throughFactory(final String f, final CallTo c, final int hops) {
        final Term returned = onlyTarget(c).getReturned();
        if (isTooDeep(hops) || returned == null || returned instanceof Unknown) {
            return new FieldRead(f, c);
        }
        following++;
        try {
            return givenArguments(f, c, resolve(f, returned, hops + 1));
        } finally {
            following--;
        }
    }

    // The field's value given the call's arguments, unless it reads a field of no parameter, which they can't give
    private Term givenArguments(final String f, final CallTo c, final Term inFactory) {
        return inFactory instanceof FieldRead && !(((FieldRead) inFactory).getReceiver() instanceof Param)
                ? new FieldRead(f, c)
                : w.substitution.subst(inFactory, c.actuals());
    }

    private boolean isTooDeep(final int hops) {
        if (following >= w.g.limits.getFactoriesFollowed()) {
            w.reached("factoriesFollowed", w.g.limits.getFactoriesFollowed(), "what a field holds is unknown");
            return true;
        }
        return !withinHops(hops);
    }

    private boolean withinHops(final int hops) {
        if (hops < w.g.limits.getFieldHops()) {
            return true;
        }
        w.reached("fieldHops", w.g.limits.getFieldHops(), "what a field holds is unknown");
        return false;
    }

    // A field of an object just made holds what its constructor stored, final or not: a setter called on it before
    // the read is not seen, and a body chosen on that reading is checked in the application
    private static boolean keeps(final MethodSummary s, final String f) {
        return s.getStores().containsKey(f);
    }

    private Term stored(final Term stored, final CallTo c, final String f) {
        if (stored instanceof Param) {
            return c.actuals().getOrDefault(((Param) stored).getSlot(), new Unknown("arg"));
        }
        return stored == null ? new FieldRead(f, c) : w.substitution.subst(stored, c.actuals());
    }
}
