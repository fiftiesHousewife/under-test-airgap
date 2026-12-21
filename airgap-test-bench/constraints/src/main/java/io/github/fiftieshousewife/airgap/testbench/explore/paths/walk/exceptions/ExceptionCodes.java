package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.SuperCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Branches;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Shared;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * The code an exception made in the application carries: a code its constructor passes up to a superclass, followed up
 * the superclasses, or else the code its exception mapper gives it.
 */
public final class ExceptionCodes {

    private static final int MOST_HOPS = 6;

    private final ClassIndex classes;
    private final ErrorMappers mappers;
    private final BiFunction<String, String, SuperCall> superCalls;

    /**
     * @param superCalls the call each constructor, by its class and descriptor, makes of its superclass's constructor
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The walk's own readers, shared on purpose")
    public ExceptionCodes(final ClassIndex classes, final ErrorMappers mappers,
            final BiFunction<String, String, SuperCall> superCalls) {
        this.classes = classes;
        this.mappers = mappers;
        this.superCalls = superCalls;
    }

    /** @return the code an exception made by the constructor carries, with the arguments it is made with */
    public Term of(final String type, final String desc, final Map<Integer, Term> actual) {
        return code(new Made(type, desc, actual), 0);
    }

    private Term code(final Made made, final int hops) {
        final Term found = hops < MOST_HOPS && classes.names().contains(made.type) ? fromConstructor(made, hops) : null;
        if (found != null) {
            return found;
        }
        final String mapped = mappers.codeOf(made.type);
        return mapped != null ? new Const(mapped) : new Unknown("code");
    }

    private Term fromConstructor(final Made made, final int hops) {
        final SuperCall s = superCalls.apply(made.type, made.desc);
        final Term own = s.getArguments()
                .stream()
                .map(arg -> substituted(arg, made.actual))
                .filter(ExceptionCodes::isCode)
                .findFirst()
                .orElse(null);
        if (own != null) {
            return own;
        }
        final Term deeper = up(made, s, hops);
        return deeper instanceof Unknown ? null : deeper;
    }

    private static boolean isCode(final Term t) {
        final String r = Codes.render(t);
        return !"*".equals(r) && Codes.isCode(r.replace("*", "x"));
    }

    private Term up(final Made made, final SuperCall s, final int hops) {
        final String parent = classes.superOf(made.type);
        if (s.getDescriptor() == null || !classes.names().contains(parent)) {
            return new Unknown("code");
        }
        final List<Term> passed = s.getArguments()
                .stream()
                .map(arg -> substituted(arg, made.actual))
                .collect(Collectors.toList());
        final Map<Integer, Term> up = CallTo.bySlot(s.getDescriptor(), new Unknown("this"), passed);
        return code(new Made(parent, s.getDescriptor(), up), hops + 1);
    }

    static Term substituted(final Term e, final Map<Integer, Term> actual) {
        if (e instanceof Param) {
            return actual.getOrDefault(((Param) e).getSlot(), new Unknown("arg"));
        }
        if (e instanceof Joined) {
            final Joined j = (Joined) e;
            return new Joined(j.getRecipe(), Branches.each(j.getParts(), x -> substituted(x, actual)));
        }
        if (e instanceof Shared) {
            return ((Shared) e).in(actual);
        }
        return e instanceof Merge ? merge((Merge) e, actual) : e;
    }

    private static Term merge(final Merge m, final Map<Integer, Term> actual) {
        if (m.getWhen() == null) {
            return new Merge(Branches.each(m.getValues(), x -> substituted(x, actual)), null);
        }
        return new Merge(Branches.each(m.getValues(), x -> substituted(x, actual)),
                Branches.whenEach(m.getWhen(), c -> condition(c, actual)));
    }

    private static Condition condition(final Condition c, final Map<Integer, Term> actual) {
        return c.on(substituted(c.getLeft(), actual), c.getRight() == null ? null : substituted(c.getRight(), actual));
    }

    // An exception made by a constructor, with the arguments it is made with
    private static final class Made {

        private final String type;
        private final String desc;
        private final Map<Integer, Term> actual;

        Made(final String type, final String desc, final Map<Integer, Term> actual) {
            this.type = type;
            this.desc = desc;
            this.actual = actual;
        }
    }
}
