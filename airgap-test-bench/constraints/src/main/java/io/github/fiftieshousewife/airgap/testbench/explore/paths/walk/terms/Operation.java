package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import lombok.Getter;

@Getter
public final class Operation extends Term {

    private static final long serialVersionUID = 1L;
    private final String operator;
    private final Term left;
    private final Term right;

    public Operation(final String operator, final Term left, final Term right) {
        this.operator = operator;
        this.left = left;
        this.right = right;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Operation && same((Operation) o);
    }

    private boolean same(final Operation o) {
        return o.operator.equals(operator) && Objects.equals(o.left, left) && Objects.equals(o.right, right);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(operator, left, right);
    }

    @Override
    public String toString() {
        return right == null ? operator + "(" + left + ")" : "(" + left + " " + operator + " " + right + ")";
    }
}
