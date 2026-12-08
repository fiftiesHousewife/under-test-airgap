package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;

/** A stand-in database, opened beneath the dialect, as the work on its data needs it. */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "What H2 throws, by reflection, is thrown as it is, whatever it is")
public interface Database {

    /**
     * @param sql a query, H2's own
     * @param columns how many of its columns to give
     * @param parameters its text parameters, in order
     * @return each row it gives, its first columns as text
     * @throws Exception what H2 throws
     */
    List<String[]> rows(String sql, int columns, String... parameters) throws Exception;

    /**
     * @param sql a statement, H2's own, run past the dialect's rules
     * @throws Exception what H2 throws
     */
    void run(String sql) throws Exception;
}
