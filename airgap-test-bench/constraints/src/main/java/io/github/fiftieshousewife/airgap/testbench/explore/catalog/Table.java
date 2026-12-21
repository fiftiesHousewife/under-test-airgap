package io.github.fiftieshousewife.airgap.testbench.explore.catalog;

import java.util.List;
import java.util.Optional;
import lombok.Value;

/** A table of the stand-in's schema, with its columns and its foreign keys. */
@Value
public class Table {

    String name;
    List<Column> columns;
    List<ForeignKey> keys;

    /**
     * @param column one of its columns' names
     * @return the foreign key that column holds, if it holds one
     */
    public Optional<ForeignKey> keyOf(final String column) {
        return keys.stream().filter(key -> key.getColumn().equals(column)).findFirst();
    }
}
