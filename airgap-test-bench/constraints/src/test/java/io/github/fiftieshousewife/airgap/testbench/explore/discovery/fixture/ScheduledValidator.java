package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.Collections;
import java.util.Map;

public final class ScheduledValidator {

    public int check(final Map<String, Object> body) {
        final TermSchedule schedule = new TermSchedule(Collections.emptyList());
        if (body.get("term") == null) {
            throw new TermsInvalid(Collections.singletonList(new TermError("term")));
        }
        return schedule.size();
    }
}
