package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Map;

public final class KindValidator {

    public enum Kind {
        SINGLE,
        GROUP;

        public boolean isGroup() {
            return this == GROUP;
        }

        public Purpose getPurpose() {
            return Purpose.TRADE;
        }
    }

    public enum Purpose {
        TRADE,
        HOME;

        public boolean isHome() {
            return this == HOME;
        }
    }

    public void validate(final Map<String, String> body) {
        if (Kind.valueOf(body.get("kind")).isGroup() && body.get("groupId") == null) {
            throw new IllegalArgumentException("groupId");
        }
    }

    public void derived(final Map<String, String> body) {
        if (!Kind.valueOf(body.get("kind")).getPurpose().isHome()) {
            throw new IllegalArgumentException("kind");
        }
    }
}
