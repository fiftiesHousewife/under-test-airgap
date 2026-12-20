package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import lombok.AccessLevel;
import java.util.Objects;
import lombok.Getter;

@Getter
public final class FirstItem extends Term {

    private static final long serialVersionUID = 2L;
    private final Term of;
    @Getter(AccessLevel.NONE)
    private final int hash;

    public FirstItem(final Term of) {
        this.of = of;
        this.hash = Terms.hashOf(of);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof FirstItem && ((FirstItem) o).hash == hash && Objects.equals(((FirstItem) o).of, of);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return of + "[]";
    }
}
