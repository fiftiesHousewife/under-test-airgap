package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

// The values a solve gives where a value is not one the application holds: one it cannot work out, and a run that
// threw
public final class Outcomes {

    public static final Object UNKNOWN = new Object() {
        @Override
        public String toString() {
            return "?";
        }
    };
    public static final Object THROWS = new Object() {
        @Override
        public String toString() {
            return "throws";
        }
    };

    private Outcomes() {
    }
}
