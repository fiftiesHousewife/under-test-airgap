package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.allocation;

// Fails an allocation, at the frame a failure is recorded at
public final class AllocationValidator {

    private AllocationValidator() {
    }

    public static void fail(final String message) {
        throw new IllegalArgumentException(message);
    }
}
