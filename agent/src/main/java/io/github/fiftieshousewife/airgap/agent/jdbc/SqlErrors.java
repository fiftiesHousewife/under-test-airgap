package io.github.fiftieshousewife.airgap.agent.jdbc;

/** The error code a JDBC exception carries, read by reflection, since the agent can't name JDBC's types. */
public final class SqlErrors {

    private SqlErrors() {
    }

    /**
     * @param thrown what a JDBC method threw
     * @return its {@code getErrorCode()}, or 0 for anything that has none
     */
    public static int codeOf(final Throwable thrown) {
        try {
            return (Integer) thrown.getClass().getMethod("getErrorCode").invoke(thrown);
        } catch (ReflectiveOperationException | ClassCastException | SecurityException notJdbc) {
            return 0;
        }
    }
}
