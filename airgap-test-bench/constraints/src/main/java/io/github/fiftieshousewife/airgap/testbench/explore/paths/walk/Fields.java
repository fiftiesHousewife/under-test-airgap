package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;

// A field read on an object, followed to what the constructor or builder that made it stored in the field
final class Fields {

    private static final int MOST_HOPS = 12;

    private final MethodWalk w;

    Fields(final MethodWalk w) {
        this.w = w;
    }

    Term substituted(final FieldRead field, final Map<Integer, Term> actual) {
        if (field.getReceiver().equals(MethodWalk.THIS) && actual.containsKey(0)) {
            final Term self = actual.get(0);
            return self.equals(MethodWalk.THIS)
                    ? ownField(field.getField(), self)
                    : resolve(field.getField(), self, 0);
        }
        return resolve(field.getField(), w.substitution.subst(field.getReceiver(), actual), 0);
    }

    Term constantOf(final Term recv, final String field) {
        if (!(recv instanceof StaticRead)) {
            return null;
        }
        return w.g.constantField(((StaticRead) recv).getOwner(), ((StaticRead) recv).getField(), field);
    }

    Term ownField(final String f, final Term recv) {
        if (recv.equals(MethodWalk.THIS) && !w.isStatic() && w.storedSoFar.containsKey(f)) {
            return w.storedSoFar.get(f);
        }
        return new FieldRead(f, recv);
    }

    Term resolve(final String f, final Term recv, final int hops) {
        final Term known = constantOf(recv, f);
        if (known != null) {
            return known;
        }
        if (recv instanceof Merge && hops < MOST_HOPS) {
            return eachBranch(f, (Merge) recv, hops);
        }
        return isOurCall(recv, hops) ? viaCall(f, (CallTo) recv, hops) : new FieldRead(f, recv);
    }

    private Term eachBranch(final String f, final Merge recv, final int hops) {
        final List<Term> xs = recv.getValues()
                .stream()
                .map(x -> resolve(f, x, hops + 1))
                .distinct()
                .collect(Collectors.toList());
        return xs.size() == 1 ? xs.get(0) : new Merge(xs);
    }

    private boolean isOurCall(final Term recv, final int hops) {
        return hops <= MOST_HOPS && recv instanceof CallTo && w.g.classes.names().contains(((CallTo) recv).getOwner());
    }

    private Term viaCall(final String f, final CallTo c, final int hops) {
        final MethodSummary s = onlyTarget(c);
        if (!s.isReturnsThis() && !isMade(c)) {
            return new FieldRead(f, c);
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
        return ts.size() == 1
                ? w.g.summary(ts.get(0), w.depth + 1)
                : MethodSummary.EMPTY;
    }

    private static boolean isMade(final CallTo c) {
        return "<init>".equals(c.getName());
    }

    // A field of an object just made holds what its constructor stored, final or not: a setter called on it before
    // the read is not seen, and a body chosen on that reading is checked in the application
    private static boolean keeps(final MethodSummary s, final String f) {
        return s.getStores().containsKey(f);
    }

    private static Term stored(final Term stored, final CallTo c, final String f) {
        if (stored instanceof Param) {
            return actualsOf(c).getOrDefault(((Param) stored).getSlot(), new Unknown("arg"));
        }
        return stored instanceof Const ? stored : new FieldRead(f, c);
    }

    private static Map<Integer, Term> actualsOf(final CallTo c) {
        final Map<Integer, Term> actual = new HashMap<>();
        int slot = 0;
        if (c.getReceiver() != null) {
            actual.put(slot++, c.getReceiver());
        }
        final Type[] types = Type.getArgumentTypes(c.getDescriptor());
        for (int k = 0; k < c.getArguments().size() && k < types.length; k++) {
            actual.put(slot, c.getArguments().get(k));
            slot += types[k].getSize();
        }
        return actual;
    }
}
