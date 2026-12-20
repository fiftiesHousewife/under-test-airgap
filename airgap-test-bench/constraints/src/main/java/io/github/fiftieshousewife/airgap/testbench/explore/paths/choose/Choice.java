package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Value;

/**
 * The body chosen for a request, the log of each edit made to the example and the path it was made for, and what the
 * analysis didn't know (see {@link Gaps}).
 */
@Value
public class Choice {

    Object body;
    List<String> log;
    Gaps gaps;

    Choice(final Object body, final List<String> log, final Gaps gaps) {
        this.body = body;
        this.log = Collections.unmodifiableList(new ArrayList<>(log));
        this.gaps = gaps;
    }
}
