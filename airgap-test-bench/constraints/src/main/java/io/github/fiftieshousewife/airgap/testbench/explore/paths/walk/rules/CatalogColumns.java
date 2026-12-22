package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.ForeignKey;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Table;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns.Column;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

// An entity's columns with the constraints the database's catalog holds on them, in place of those its annotations
// declare: the annotations still map each field to its column, which the catalog can't. Names are matched in any case,
// as a database may keep them in capitals
final class CatalogColumns {

    private static final int LARGEST_TEXT = 1_000_000_000;

    private CatalogColumns() {
    }

    // The entity's columns as the catalog has them, each the annotations map that the catalog holds; null where the
    // catalog holds no table of the entity's
    static EntityColumns of(final EntityColumns annotated, final Catalog catalog) {
        final Optional<Table> table = catalog.tables()
                .stream()
                .filter(t -> lower(t.getName()).equals(lower(annotated.getTable())))
                .findFirst();
        return table.map(t -> new EntityColumns(annotated.getEntity(), annotated.getTable(), annotated.getColumns()
                        .stream()
                        .map(c -> column(t, c))
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList()), lower(catalog.uniqueKeys(t.getName()))))
                .orElse(null);
    }

    private static Column column(final Table table, final Column mapped) {
        return table.getColumns()
                .stream()
                .filter(c -> lower(c.getName()).equals(lower(mapped.getColumn())))
                .findFirst()
                .map(c -> Column.builder()
                        .field(mapped.getField())
                        .column(mapped.getColumn())
                        .nullable(c.isNullable())
                        .unique(c.isUnique())
                        .length(lengthOf(c.getType(), c.getSize()))
                        .references(table.keyOf(c.getName())
                                .map(ForeignKey::getRefersTo)
                                .map(CatalogColumns::lower)
                                .orElse(null))
                        .build())
                .orElse(null);
    }

    // A column of characters, whose size is how many it holds; a number's size is its digits, which no length rule is
    private static boolean isText(final String type) {
        final String upper = String.valueOf(type).toUpperCase(Locale.ROOT);
        return upper.contains("CHAR") && !upper.contains("LARGE");
    }

    // The length a text column holds, or 0 for none: a column at H2's largest length is one the real database's text
    // type, which has none, was turned into
    private static int lengthOf(final String type, final int size) {
        return isText(type) && size < LARGEST_TEXT ? size : 0;
    }

    private static List<List<String>> lower(final List<List<String>> keys) {
        return keys.stream()
                .map(key -> key.stream()
                        .map(CatalogColumns::lower)
                        .collect(Collectors.toList()))
                .collect(Collectors.toList());
    }

    private static String lower(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
