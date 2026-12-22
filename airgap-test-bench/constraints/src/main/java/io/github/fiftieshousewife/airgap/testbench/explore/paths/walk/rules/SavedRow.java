package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.Value;

// A row an endpoint saves, and the rules on it: each constraint on a column the body's fields reach, and each unique
// key over several columns any of them reaches, with what every rule on the row shares
@Value
@Builder
class SavedRow {
    EntityColumns entity;
    Map<String, Set<String>> fields;
    int status;
    List<List<String>> triggers;
    Decided decided;

    Stream<Rule> rules() {
        return Stream.concat(entity.getColumns()
                        .stream()
                        .filter(c -> fields.containsKey(c.getColumn()))
                        .flatMap(this::ofColumn),
                together());
    }

    private Stream<Rule> ofColumn(final Column c) {
        final String length = String.format(Locale.ROOT, "at most %d characters", c.getLength());
        return Stream.of(
                        c.isNullable() ? null : new SimpleEntry<>("not null", Category.REQUIRED),
                        isUnique(c) ? new SimpleEntry<>("unique", Category.SIMPLE) : null,
                        c.getLength() > 0 ? new SimpleEntry<>(length, Category.SIMPLE) : null,
                        c.getReferences() == null ? null
                                : new SimpleEntry<>("a row of " + c.getReferences(), Category.PREREQUISITE))
                .filter(Objects::nonNull)
                .map(constraint -> rule(entity.getTable() + "." + c.getColumn(), constraint,
                        Collections.singletonList(c.getColumn())));
    }

    private boolean isUnique(final Column c) {
        return c.isUnique() || entity.getUniqueTogether().contains(Collections.singletonList(c.getColumn()));
    }

    private Stream<Rule> together() {
        return entity.getUniqueTogether()
                .stream()
                .filter(columns -> columns.size() > 1 && columns.stream().anyMatch(fields::containsKey))
                .map(columns -> rule(String.format(Locale.ROOT, "%s(%s)", entity.getTable(),
                        String.join(", ", columns)), new SimpleEntry<>("unique", Category.COMPLEX), columns));
    }

    private Rule rule(final String site, final Map.Entry<String, Category> constraint, final List<String> columns) {
        return Rule.builder()
                .site(site)
                .code(constraint.getKey())
                .arguments(Collections.emptyList())
                .status(status)
                .kind(constraint.getValue())
                .fields(new ArrayList<>(columns.stream()
                        .flatMap(c -> fields.getOrDefault(c, Collections.emptySet()).stream())
                        .collect(Collectors.toCollection(TreeSet::new))))
                .triggers(triggers)
                .cases(Collections.emptyList())
                .decided(decided)
                .build();
    }
}
