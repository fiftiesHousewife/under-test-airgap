package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

public class Kinds {

    public void checked(final int kind) {
        if (kind == Kind.JOINT.code) {
            throw new IllegalArgumentException("joint.not.supported");
        }
    }

    public enum Kind {
        INDIVIDUAL(1),
        JOINT(3);

        final int code;

        Kind(final int code) {
            this.code = code;
        }
    }
}
