package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import java.util.function.UnaryOperator;
import lombok.AccessLevel;
import lombok.Getter;

@Getter
public final class FieldRead extends Term {

    private static final long serialVersionUID = 1L;
    private final String field;
    private final Term receiver;
    @Getter(AccessLevel.NONE)
    private final int hash;

    public FieldRead(final String field, final Term receiver) {
        this.field = field;
        this.receiver = receiver;
        this.hash = Objects.hash(field, receiver);
    }

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final Term r = part(f, receiver);
        return r == receiver ? this : new FieldRead(field, r);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        if (!(o instanceof FieldRead)) {
            return false;
        }
        final FieldRead g = (FieldRead) o;
        return g.hash == hash && field.equals(g.field) && Objects.equals(receiver, g.receiver);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return receiver + "." + field;
    }
}
