package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.unrelated.far;

// Fails two packages below the parsers, too far for their reads to be taken
public final class Far {

    private Far() {
    }

    public static void fail() {
        throw new IllegalStateException("far");
    }
}
