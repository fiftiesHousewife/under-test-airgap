package io.github.fiftieshousewife.airgap.dialects.recorded;

import java.util.function.Consumer;

/**
 * What one statement on a stand-in was bound and ran, for a listener that records values: the values set on its
 * placeholders, the SQL each execute ran, and, once one has run, an {@link Execution} told for each set of values it
 * ran with.
 */
public final class StatementValues {

    private final Bindings bindings = new Bindings();
    private final Consumer<Execution> told;
    private String ran;

    /** @param told what is told each run, or null to note nothing */
    public StatementValues(final Consumer<Execution> told) {
        this.told = told;
    }

    /**
     * @param method the name of the method called on the statement
     * @param arguments for a setter, the placeholder's position and its value
     * @param sql the SQL the statement runs, if the call runs it: its own, or the one it was prepared with
     */
    public void called(final String method, final Object[] arguments, final String sql) {
        if (isExecute(method)) {
            ran = sql;
        }
        if (told != null) {
            bindings.noted(method, arguments);
        }
    }

    /**
     * @param method the name of the method that ran
     * @param answer what it gave: a count of rows changed, or anything else for none
     */
    public void executed(final String method, final Object answer) {
        if (told == null || !isExecute(method)) {
            return;
        }
        final long updated = answer instanceof Number ? ((Number) answer).longValue() : -1;
        bindings.ran(method).forEach(values -> told.accept(Execution.builder().sql(ran).how(method).values(values)
                .updated(updated).build()));
    }

    /**
     * @param made the method that gave the result
     * @param answer what it gave: a result set, or anything else, passed through
     * @param told what is told when the result ends, or null to read nothing
     * @return the result read, as from the SQL the statement last ran
     */
    public Reading reading(final String made, final Object answer, final Consumer<ResultRead> told) {
        return new Reading(answer, ResultRead.builder().sql(ran).made(made).build(), told);
    }

    private static boolean isExecute(final String method) {
        return method.startsWith("execute");
    }
}
