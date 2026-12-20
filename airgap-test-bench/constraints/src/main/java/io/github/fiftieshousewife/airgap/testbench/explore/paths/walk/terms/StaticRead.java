package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import lombok.Getter;

@Getter
public final class StaticRead extends Term {

    private static final long serialVersionUID = 1L;
    private final String owner;
    private final String field;

    public StaticRead(final String owner, final String field) {
        this.owner = owner;
        this.field = field;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof StaticRead && ((StaticRead) o).owner.equals(owner) && ((StaticRead) o).field.equals(field);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(owner, field);
    }

    @Override
    public String toString() {
        return Terms.simple(owner) + "." + field;
    }
}
