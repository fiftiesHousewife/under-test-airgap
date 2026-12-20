package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

/** Names as the explorer's log shows them. */
public final class Names {

    private Names() {
    }

    /**
     * @param internalName a class's internal name
     * @return its name without its package
     */
    public static String simple(final String internalName) {
        return internalName.substring(internalName.lastIndexOf('/') + 1);
    }
}
