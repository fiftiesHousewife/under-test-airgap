package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;

@Getter
@SuppressWarnings("serial")
@SuppressFBWarnings(value = "EI_EXPOSE_REP2",
        justification = "A term is never changed once built, and the walk shares its parts rather than copy them")
public final class Shared extends Term {

    private static final long serialVersionUID = 1L;
    private final Term of;
    private final Map<Integer, Term> env;
    private final Set<Integer> free;
    @Getter(AccessLevel.NONE)
    private final int hash;
    @Getter(AccessLevel.NONE)
    @SuppressFBWarnings(value = "SE_TRANSIENT_FIELD_NOT_RESTORED", justification = "A cache, made again on first use")
    private transient Term wholeTerm;

    public Shared(final Term of, final Map<Integer, Term> env) {
        this.of = of;
        this.env = env;
        if (env == null) {
            this.free = of instanceof Shared ? ((Shared) of).free : Slots.slots(of, new HashSet<>(), 0);
        } else {
            this.free = env.values().stream()
                    .flatMap(v -> Slots.slots(v, new HashSet<>(), 0).stream())
                    .collect(Collectors.toSet());
        }
        this.hash = Objects.hash(of, env);
    }

    public Shared in(final Map<Integer, Term> actual) {
        if (free.isEmpty()) {
            return this;
        }
        final Map<Integer, Term> given = new HashMap<>();
        for (final int slot : free) {
            given.put(slot, actual.getOrDefault(slot, new Unknown("arg" + slot)));
        }
        return Terms.interned(new Shared(this, given));
    }

    public Term whole() {
        if (wholeTerm == null) {
            final Term inner = of instanceof Shared ? ((Shared) of).whole() : of;
            wholeTerm = env == null ? inner : Renamed.rename(inner, env, 0);
        }
        return wholeTerm;
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public boolean equals(final Object o) {
        return o == this || o instanceof Shared && ((Shared) o).hash == hash && ((Shared) o).of.equals(of)
                && sameEnv(((Shared) o).env);
    }

    // Each slot given an equal term: by reference first, as interned terms are, and walked only if that fails
    private boolean sameEnv(final Map<Integer, Term> other) {
        return env == null ? other == null : other != null && (sameReferences(other) || env.equals(other));
    }

    private boolean sameReferences(final Map<Integer, Term> other) {
        return other.size() == env.size()
                && env.entrySet().stream().allMatch(x -> other.get(x.getKey()) == x.getValue());
    }

    @Override
    public String toString() {
        return "ref#" + Integer.toHexString(hash) + (env == null ? "" : " with " + env);
    }
}
