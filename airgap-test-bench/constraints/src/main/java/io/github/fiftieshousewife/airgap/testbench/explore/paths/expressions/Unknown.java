package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/** A value the analysis can't follow, with why: an instruction it doesn't read, a loop, or a bound reached. */
@Value
public class Unknown implements Fixed {

    String why;

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "?%s", why);
    }
}
