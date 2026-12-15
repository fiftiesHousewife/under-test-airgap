package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

// A status kept as a number, as an entity's state often is
public enum MemberStatus {
    PENDING(100),
    ACTIVE(300),
    CLOSED(600);

    private final Integer value;

    MemberStatus(final Integer value) {
        this.value = value;
    }

    public static MemberStatus fromInt(final Integer value) {
        for (final MemberStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        return PENDING;
    }

    public Integer getValue() {
        return value;
    }

    public boolean isActive() {
        return value.equals(ACTIVE.getValue());
    }
}
