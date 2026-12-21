package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.SuperCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Renamed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * The code an exception made in the application carries: a code its constructor passes up to a superclass, followed up
 * the superclasses, or else the code its exception mapper gives it.
 */
public final class ExceptionCodes {


    private final ClassIndex classes;
    private final ErrorMappers mappers;
    private final BiFunction<String, String, SuperCall> superCalls;
    private int mostHops = 6;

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

    /** Follows at most that many constructors, each calling the next, to find an exception's code. */
    public void followingUpTo(final int hops) {
        this.mostHops = hops;
    }

    /** @return the code an exception made by the constructor carries, with the arguments it is made with */
    public Term of(final String type, final String desc, final Map<Integer, Term> actual) {
        return code(new Made(type, desc, actual), 0);
    }

    private Term code(final Made made, final int hops) {
        final boolean own = classes.names().contains(made.type);
        final Term found = own && hops < mostHops ? fromConstructor(made, hops) : null;
        return found != null ? found : mapped(made, own && hops >= mostHops);
    }

    private Term mapped(final Made made, final boolean pastHops) {
        final String mapped = mappers.codeOf(made.type);
        if (mapped != null) {
            return new Const(mapped);
        }
        return new Unknown(pastHops ? String.format(Locale.ROOT, "code, exceptionHops %d reached", mostHops) : "code");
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
        return Renamed.rename(e, actual, 0);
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
