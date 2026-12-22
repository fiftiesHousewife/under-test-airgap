package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns.Column;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Where an entity's annotations and the database's catalog differ on a column the body reaches, or on a unique key
// over several columns: the rules are the catalog's, as the database is what refuses a row, and each difference is
// listed for a person to read, since the application's own checks may follow its annotations
final class Disagreements {

    private static final List<Map.Entry<String, Function<Column, Object>>> ASPECTS = Arrays.asList(
            new SimpleEntry<>("may be null", Column::isNullable),
            new SimpleEntry<>("unique", Column::isUnique),
            new SimpleEntry<>("length", Column::getLength),
            new SimpleEntry<>("refers to", Column::getReferences));

    private Disagreements() {
    }

    static List<String> between(final EntityColumns annotated, final EntityColumns catalog,
            final List<String> reached) {
        final List<String> out = new ArrayList<>();
        annotated.getColumns()
                .stream()
                .filter(c -> reached.contains(c.getColumn()))
                .forEach(c -> out.addAll(ofColumn(annotated.getTable(), c, inCatalog(catalog, c))));
        out.addAll(keys(annotated, catalog, reached));
        return out;
    }

    private static Column inCatalog(final EntityColumns catalog, final Column mapped) {
        return catalog.getColumns()
                .stream()
                .filter(c -> c.getColumn().equals(mapped.getColumn()))
                .findFirst()
                .orElse(null);
    }

    private static List<String> ofColumn(final String table, final Column annotated, final Column catalog) {
        if (catalog == null) {
            return Arrays.asList(String.format(Locale.ROOT, "%s.%s: mapped by the annotations, not in the catalog",
                    table, annotated.getColumn()));
        }
        return ASPECTS.stream()
                .filter(aspect -> isDeclared(aspect.getKey(), annotated))
                .filter(aspect -> !Objects.equals(aspect.getValue().apply(annotated), aspect.getValue().apply(catalog)))
                .map(aspect -> String.format(Locale.ROOT, "%s.%s %s: %s by the annotations, %s by the catalog", table,
                        annotated.getColumn(), aspect.getKey(), aspect.getValue().apply(annotated),
                        aspect.getValue().apply(catalog)))
                .collect(Collectors.toList());
    }

    // A length the annotations leave out is JPA's default, which no column need keep
    private static boolean isDeclared(final String aspect, final Column annotated) {
        return !"length".equals(aspect) || annotated.getLength() > 0;
    }

    // Each unique key over several columns, one of which the body reaches, that only one source has
    private static Stream<String> keysOnlyIn(final EntityColumns one, final EntityColumns other,
            final List<String> reached) {
        return one.getUniqueTogether()
                .stream()
                .filter(key -> key.size() > 1 && key.stream().anyMatch(reached::contains))
                .filter(key -> !other.getUniqueTogether().contains(key))
                .map(key -> String.format(Locale.ROOT, "%s(%s)", one.getTable(), String.join(", ", key)));
    }

    private static List<String> keys(final EntityColumns annotated, final EntityColumns catalog,
            final List<String> reached) {
        return Stream.concat(
                        keysOnlyIn(annotated, catalog, reached)
                                .map(key -> String.format(Locale.ROOT, "%s unique: only by the annotations", key)),
                        keysOnlyIn(catalog, annotated, reached)
                                .map(key -> String.format(Locale.ROOT, "%s unique: only by the catalog", key)))
                .collect(Collectors.toList());
    }
}
