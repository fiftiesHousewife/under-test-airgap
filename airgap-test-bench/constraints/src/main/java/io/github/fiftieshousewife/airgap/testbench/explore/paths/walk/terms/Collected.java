package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.util.Objects;
import lombok.Getter;

@Getter
public final class Collected extends Term {

    private static final long serialVersionUID = 1L;
    private final Made made;
    private final Term elements;

    public Collected(final Made made, final Term elements) {
        this.made = made;
        this.elements = elements;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Collected && ((Collected) o).made.equals(made)
                && Objects.equals(((Collected) o).elements, elements);
    }

    @Override
    public int hashCode() {
        return Terms.hashOf(made, elements);
    }

    @Override
    public String toString() {
        return "collection" + "{" + elements + "}";
    }
}
