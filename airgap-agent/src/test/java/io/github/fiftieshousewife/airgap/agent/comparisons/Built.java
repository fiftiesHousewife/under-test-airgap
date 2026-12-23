package io.github.fiftieshousewife.airgap.agent.comparisons;

public class Built {

    private final String code;

    public Built(final String code, final int version) {
        this.code = code + version;
    }

    public Built(final String code) {
        this(named(code), 1);
    }

    private static String named(final String code) {
        if (code == null) {
            throw new IllegalArgumentException("no code");
        }
        return code;
    }

    @Override
    public String toString() {
        return code;
    }
}
