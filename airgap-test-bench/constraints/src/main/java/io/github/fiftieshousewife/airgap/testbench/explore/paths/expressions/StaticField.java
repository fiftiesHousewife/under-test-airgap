package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** A static field, such as an enum's constant, by its class's internal name and its own name. */
@Value
public class StaticField implements Fixed {

    String owner;
    String name;

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s.%s", Texts.simple(owner), name);
    }
}
