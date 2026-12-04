package io.github.fiftieshousewife.airgap.dialects.jdbc;

// The error code of what JDBC threw, read by reflection, or 0 for anything else.
final class Errors {

    private Errors() {
    }

    static int codeOf(final Exception thrown) {
        try {
            return (Integer) thrown.getClass().getMethod("getErrorCode").invoke(thrown);
        } catch (ReflectiveOperationException | ClassCastException notJdbc) {
            return 0;
        }
    }
}
