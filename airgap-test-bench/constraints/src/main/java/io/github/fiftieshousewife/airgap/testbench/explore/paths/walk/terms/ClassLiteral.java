package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import java.io.Serializable;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/** A class named in code as {@code Name.class}: a constant's value, loaded as the class where the solve runs. */
@Getter
@EqualsAndHashCode
public final class ClassLiteral implements Serializable {

    private static final long serialVersionUID = 1L;
    private final String className;

    public ClassLiteral(final String className) {
        this.className = className;
    }

    @Override
    public String toString() {
        return className + ".class";
    }
}
