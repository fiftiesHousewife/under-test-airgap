package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import java.util.Optional;

/** A value the application can read back from a column, where a filler of the column's type alone isn't one. */
@FunctionalInterface
public interface ColumnValues {

    /**
     * @param table the table, as the database names it
     * @param column the column, as the database names it
     * @return a value the application can read from the column, if the column needs one of a few
     */
    Optional<String> valueFor(String table, String column);
}
