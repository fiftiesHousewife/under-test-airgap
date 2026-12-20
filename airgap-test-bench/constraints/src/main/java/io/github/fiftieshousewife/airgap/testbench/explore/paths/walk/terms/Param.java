package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import lombok.Getter;

@Getter
public final class Param extends Term {

    private static final long serialVersionUID = 1L;
    private final int slot;

    public Param(final int slot) {
        this.slot = slot;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Param && ((Param) o).slot == slot;
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(slot);
    }

    @Override
    public String toString() {
        return "p" + slot;
    }
}
