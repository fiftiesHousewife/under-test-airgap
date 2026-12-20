package io.github.fiftieshousewife.airgap.testbench.explore.paths.values;

import java.util.Locale;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/** What a method run on the request's values threw: the failure a catch block's path holds. */
@Getter
@EqualsAndHashCode
public final class Thrown {

    private final String type;

    /** @param type the exception's class's name */
    public Thrown(final String type) {
        this.type = type;
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "threw %s", type);
    }
}
