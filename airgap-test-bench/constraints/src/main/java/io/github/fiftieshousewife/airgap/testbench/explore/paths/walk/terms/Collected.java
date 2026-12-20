package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import lombok.AccessLevel;
import java.util.Objects;
import lombok.Getter;

@Getter
public final class Collected extends Term {

    private static final long serialVersionUID = 2L;
    private final Made made;
    private final Term elements;
    @Getter(AccessLevel.NONE)
    private final int hash;

    public Collected(final Made made, final Term elements) {
        this.made = made;
        this.elements = elements;
        this.hash = Terms.hashOf(made, elements);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof Collected && ((Collected) o).hash == hash && ((Collected) o).made.equals(made)
                && Objects.equals(((Collected) o).elements, elements);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "collection" + "{" + elements + "}";
    }
}
