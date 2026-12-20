package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.io.Serializable;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;

@Getter
public final class Condition implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String operator;
    private final Term left;
    private final Term right;
    @Getter(AccessLevel.NONE)
    private final int hash;

    public Condition(final String operator, final Term left, final Term right) {
        this.operator = operator;
        this.left = left;
        this.right = right;
        this.hash = Objects.hash(operator, left, right);
    }

    private Object readResolve() {
        return Terms.interned(this);
    }

    public Condition on(final Term a2, final Term b2) {
        return new Condition(operator, a2, b2);
    }

    @Override
    public boolean equals(final Object o) {
        return o == this || o instanceof Condition && same((Condition) o);
    }

    private boolean same(final Condition c) {
        return c.hash == hash && operator.equals(c.operator) && Objects.equals(left, c.left)
                && Objects.equals(right, c.right);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return left + " " + operator + " " + right;
    }
}
