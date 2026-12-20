package io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies;

// A class's top two packages, the application's own as far as the class names show it: org/example of
// org/example/loans/Loans; the class's own package where it has fewer
final class TopPackages {

    private static final int DEPTH = 2;

    private TopPackages() {
    }

    static String of(final String internalName) {
        int end = -1;
        for (int each = 0; each < DEPTH; each++) {
            final int next = internalName.indexOf('/', end + 1);
            if (next < 0) {
                return end < 0 ? "" : internalName.substring(0, end);
            }
            end = next;
        }
        return internalName.substring(0, end);
    }
}
