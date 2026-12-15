package io.github.fiftieshousewife.airgap.dialects.bootprobe;

/** A pack function's class naming only java.base types, as the dialects' own functions must. */
public final class BaseOnlyFunctions {

    private BaseOnlyFunctions() {
    }

    /** @param text some text @return it twice */
    public static String twice(final String text) {
        return text + text;
    }
}
