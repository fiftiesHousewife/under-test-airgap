package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

/** A value the walk reads, as an expression over the handler's parameters, constants, fields and calls. */
@SuppressFBWarnings(value = "EI_EXPOSE_REP",
        justification = "A term is never changed once built, and the walk shares its parts rather than copy them")
public abstract class Term implements Serializable {

    private static final long serialVersionUID = 1L;
    private transient String madeText;
    private transient Set<String> fieldsRead;
    private transient int sizeCounted;
    private transient int repeatsOnceCounted;
    private transient Set<Integer> slotsFound;
    private transient Term cutDownTerm;
    private transient Boolean unknownHeld;
    private transient Boolean eachKeyRead;
    private transient Boolean repositoryCalled;

    // The term read from a file, as the one object of the terms equal to it
    protected final Object readResolve() {
        return Terms.interned(this);
    }

    /** @return its text, made once */
    public final String text() {
        if (madeText == null) {
            madeText = String.valueOf(this);
        }
        return madeText;
    }

    /** @return whether it holds a value not known, itself or any part, found once */
    public final boolean holdsUnknown() {
        if (unknownHeld == null) {
            unknownHeld = Terms.within(this).anyMatch(Unknown.class::isInstance);
        }
        return unknownHeld;
    }

    /** @return whether it reads each of the body's keys, itself or any part, found once from its parts' answers */
    public final boolean readsEachKey() {
        if (eachKeyRead == null) {
            eachKeyRead = this instanceof EachKey || readParts().stream().anyMatch(Term::readsEachKey);
        }
        return eachKeyRead;
    }

    /** @return whether it holds a call on an application's repository, itself or any part, found once */
    public final boolean callsRepository() {
        if (repositoryCalled == null) {
            repositoryCalled = this instanceof CallTo && ((CallTo) this).isOnRepository()
                    || readParts().stream().anyMatch(Term::callsRepository);
        }
        return repositoryCalled;
    }

    // Its direct parts, a shared term's being the values it is given, as the body's fields are read from them
    private List<Term> readParts() {
        final List<Term> parts = new ArrayList<>();
        if (this instanceof Shared) {
            final Map<Integer, Term> env = ((Shared) this).getEnv();
            return env == null ? parts : new ArrayList<>(env.values());
        }
        withParts(p -> {
            parts.add(p);
            return p;
        });
        return parts;
    }

    /** @return the body's fields it reads, found once */
    public final Set<String> fields() {
        if (fieldsRead == null) {
            final Set<String> out = new HashSet<>();
            BodyPaths.collect(this, out, 0);
            fieldsRead = out;
        }
        return fieldsRead;
    }

    /** @return its size with each part it repeats counted again, counted once with the count given */
    public final int plainSize(final ToIntFunction<Term> count) {
        if (sizeCounted == 0) {
            sizeCounted = count.applyAsInt(this);
        }
        return sizeCounted;
    }

    /** @return the parameter slots it reads, found once with the search given */
    public final Set<Integer> slots(final Function<Term, Set<Integer>> find) {
        if (slotsFound == null) {
            slotsFound = find.apply(this);
        }
        return slotsFound;
    }

    /** @return the term cut down to the size path reading keeps, cut once with the cutting given */
    public final Term cutDown(final UnaryOperator<Term> cutting) {
        if (cutDownTerm == null) {
            cutDownTerm = cutting.apply(this);
        }
        return cutDownTerm;
    }

    /**
     * @return the term with each of its direct parts replaced by what the function gives for it, or itself where none
     *     changed; a term with no parts is itself
     */
    public Term withParts(final UnaryOperator<Term> f) {
        return this;
    }

    // What the function gives for the part, or null for a part that is absent
    protected static Term part(final UnaryOperator<Term> f, final Term t) {
        return t == null ? null : f.apply(t);
    }

    /** @return its size with each part it repeats counted once, counted once with the count given */
    public final int sizeRepeatsOnce(final ToIntFunction<Term> count) {
        if (repeatsOnceCounted == 0) {
            repeatsOnceCounted = count.applyAsInt(this);
        }
        return repeatsOnceCounted;
    }
}
