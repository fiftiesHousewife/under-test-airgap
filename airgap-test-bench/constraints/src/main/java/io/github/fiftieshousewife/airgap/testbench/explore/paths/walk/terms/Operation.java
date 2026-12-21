package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import java.util.function.UnaryOperator;
import lombok.AccessLevel;
import lombok.Getter;

@Getter
public final class Operation extends Term {

    private static final long serialVersionUID = 2L;
    private final String operator;
    private final Term left;
    private final Term right;
    @Getter(AccessLevel.NONE)
    private final int hash;

    public Operation(final String operator, final Term left, final Term right) {
        this.operator = operator;
        this.left = left;
        this.right = right;
        this.hash = Terms.hashOf(operator, left, right);
    }

    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final Term l = part(f, left);
        final Term r = part(f, right);
        return l == left && r == right ? this : new Operation(operator, l, r);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof Operation && ((Operation) o).hash == hash && same((Operation) o);
    }

    private boolean same(final Operation o) {
        return o.operator.equals(operator) && Objects.equals(o.left, left) && Objects.equals(o.right, right);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return right == null ? operator + "(" + left + ")" : "(" + left + " " + operator + " " + right + ")";
    }
}
