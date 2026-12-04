package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.sql.Connection;
import java.util.List;

/**
 * Real migrations, written for one database, replayed the same way into H2 through the dialect flipper and into the
 * database itself.
 */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "A replay throws what its database or migration tool throws, Liquibase's Exception among them")
public interface Corpus {

    /** @return its name, which names its database and its approved files */
    String getName();

    /** @return the dialect its migrations are written in, as the dialects module names it */
    default String getDialect() {
        return "postgresql";
    }

    /** @return the folder of its own dialect rules, as a project keeps them, or null for none */
    File getRules();

    /**
     * @param connection the database to replay it into
     * @param ledger told which change each statement belongs to, as it runs
     * @return each change, in the order run, as {@code <change> <how it ran>}
     * @throws Exception what the database or the migration tool throws
     */
    List<String> replay(Connection connection, Ledger ledger) throws Exception;
}
