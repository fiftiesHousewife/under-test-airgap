package io.github.fiftieshousewife.airgap.dialects.calls;

/** The error code of what JDBC threw, read by reflection, as the driver's own classes may not be this loader's. */
public final class Errors {

    private Errors() {
    }

    /**
     * @param thrown what a call threw
     * @return its error code; 0 for anything but a JDBC error
     */
    public static int codeOf(final Exception thrown) {
        try {
            return (Integer) thrown.getClass().getMethod("getErrorCode").invoke(thrown);
        } catch (ReflectiveOperationException | ClassCastException notJdbc) {
            return 0;
        }
    }
}
