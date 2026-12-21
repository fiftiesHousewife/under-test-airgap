package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.function.UnaryOperator;
import lombok.Getter;

@Getter
@SuppressWarnings("serial")
@SuppressFBWarnings(value = "EI_EXPOSE_REP2",
        justification = "A term is never changed once built, and the walk shares its parts rather than copy them")
public final class Joined extends Term {

    private static final long serialVersionUID = 1L;
    private final String recipe;
    private final List<Term> parts;

    public Joined(final String recipe, final List<Term> parts) {
        this.recipe = recipe;
        this.parts = parts;
    }

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final List<Term> ps = Branches.each(parts, x -> part(f, x));
        return ps == parts ? this : new Joined(recipe, ps);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof Joined && ((Joined) o).recipe.equals(recipe) && ((Joined) o).parts.equals(parts);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(recipe, parts);
    }

    @Override
    public String toString() {
        return "concat(" + Codes.render(this) + ")";
    }
}
