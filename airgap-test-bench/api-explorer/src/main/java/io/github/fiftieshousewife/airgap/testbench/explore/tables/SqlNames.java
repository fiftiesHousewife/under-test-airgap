package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import java.util.Locale;

/** A table's or a column's name as the explorer compares names: lower case, without a statement's quotes. */
public final class SqlNames {

    private SqlNames() {
    }

    /** @param name a table or column as a statement names it @return the name lowercased, without quotes */
    public static String plain(final String name) {
        return name.replace("\"", "").replace("`", "").toLowerCase(Locale.ROOT);
    }
}
