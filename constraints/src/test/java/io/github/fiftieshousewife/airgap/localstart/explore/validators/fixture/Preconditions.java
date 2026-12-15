package io.github.fiftieshousewife.airgap.localstart.explore.validators.fixture;

// A check that names no field: it throws when its condition is false, as Guava's and Spring's Assert do
public final class Preconditions {

    private Preconditions() {
    }

    public static void checkArgument(final boolean condition, final String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
