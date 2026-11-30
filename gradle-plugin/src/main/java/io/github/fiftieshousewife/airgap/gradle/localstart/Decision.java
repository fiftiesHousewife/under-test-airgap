package io.github.fiftieshousewife.airgap.gradle.localstart;

import java.util.Collections;
import java.util.Map;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** For one refused call: the settings to write, or why the loop has to stop and ask a person. */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class Decision {

    private final Map<String, StandIn> settings;
    private final String stopReason;

    static Decision write(final Map<String, StandIn> settings) {
        return new Decision(settings, null);
    }

    static Decision stop(final String why) {
        return new Decision(Collections.<String, StandIn>emptyMap(), why);
    }

    /** @return whether the loop must stop for this call */
    public boolean isStop() {
        return stopReason != null;
    }
}
