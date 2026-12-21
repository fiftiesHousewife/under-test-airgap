package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import java.util.function.UnaryOperator;
import lombok.Getter;

@Getter
public final class EachKey extends Term {

    private static final long serialVersionUID = 1L;
    private final Term of;

    public EachKey(final Term of) {
        this.of = of;
    }

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final Term o = part(f, of);
        return o == of ? this : new EachKey(o);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof EachKey && Objects.equals(((EachKey) o).of, of);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(of);
    }

    @Override
    public String toString() {
        return of == null || !BodyPaths.mentionsBody(of) ? "eachKey(body)" : "eachKey(" + of + ")";
    }
}
