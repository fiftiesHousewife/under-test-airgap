package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import lombok.Getter;

@Getter
@SuppressWarnings("serial")
public final class Const extends Term {

    private static final long serialVersionUID = 1L;
    private final Object value;

    public Const(final Object value) {
        this.value = value;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Const && Objects.equals(((Const) o).value, value);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(value);
    }

    @Override
    public String toString() {
        return value instanceof String ? '"' + (String) value + '"' : String.valueOf(value);
    }
}
