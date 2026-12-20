package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import lombok.Getter;

@Getter
public final class Made extends Term {

    private static final long serialVersionUID = 1L;
    private final String type;
    private final int at;

    public Made(final String type, final int at) {
        this.type = type;
        this.at = at;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Made && ((Made) o).type.equals(type) && ((Made) o).at == at;
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(type, at);
    }

    @Override
    public String toString() {
        return "new " + Terms.simple(type);
    }
}
