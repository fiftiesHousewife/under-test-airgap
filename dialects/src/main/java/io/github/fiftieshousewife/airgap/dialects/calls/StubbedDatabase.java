package io.github.fiftieshousewife.airgap.dialects.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/**
 * What a stubbed call asks of the stand-in's database: rows made by H2, and the exceptions the application's JDBC has.
 */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What H2 or the application's JDBC throws is thrown to the application as it is")
public interface StubbedDatabase {

    /**
     * @param sql a query H2 answers, which makes a stub's rows
     * @return H2's result set, as the application reads it
     * @throws Exception what H2 throws
     */
    Object query(String sql) throws Exception;

    /**
     * @param code the database's own error number
     * @param message the error's text, as the database would word it
     * @return the exception the application's JDBC throws for it
     * @throws Exception if it can't be made
     */
    Exception error(int code, String message) throws Exception;

    /**
     * @param what what a stubbed call can't do
     * @return the exception JDBC throws for a feature a driver lacks
     * @throws Exception if it can't be made
     */
    Exception unsupported(String what) throws Exception;

    /**
     * Tells the stand-in's listener a placeholder was set or registered by its position; one set by name, not.
     *
     * @param parameter the placeholder's position, from 1, or its parameter's name
     * @param setter the method it was set by, or {@code registerOutParameter}
     * @return null, as a setter returns
     */
    Object bound(Object parameter, String setter);

    /**
     * @param results a result set this database made
     * @throws Exception what closing it throws
     */
    void close(Object results) throws Exception;
}
