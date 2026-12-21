package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.EntityColumns.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.RowSaves;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Value;

/**
 * The database's rules on the rows an endpoint saves: each constraint the entity's annotations declare on a column
 * whose value the body holds, with the body's fields the value is read from and the conditions the row is saved under.
 */
public final class RowRules {

    private final Walker walker;
    private final RowSaves saves;

    /** @param walker the walker that read the paths, for each entity's class */
    public RowRules(final Walker walker) {
        this.walker = walker;
        this.saves = new RowSaves(walker::node);
    }

    /**
     * @param paths an endpoint's paths, the rows it saves among them
     * @return a rule for each constraint on a column of a saved row that the body's fields reach
     */
    public List<Rule> of(final List<PathTo> paths) {
        return paths.stream()
                .filter(p -> Site.ROW_SAVED.equals(p.getSite().getKind()))
                .collect(Collectors.groupingBy(p -> String.valueOf(((Const) p.getSite().getCode()).getValue()),
                        TreeMap::new, Collectors.toList()))
                .entrySet()
                .stream()
                .flatMap(saved -> rulesOf(saves.columnsOf(saved.getKey()), saved.getValue()))
                .collect(Collectors.toList());
    }

    private Stream<Rule> rulesOf(final EntityColumns entity, final List<PathTo> saved) {
        if (entity == null) {
            return Stream.empty();
        }
        final RowRule made = new RowRule(entity, fieldsByColumn(saved), walker.statusOf(saved.get(0).getSite()),
                triggers(saved));
        return Stream.concat(entity.getColumns()
                        .stream()
                        .filter(c -> made.getFields().containsKey(c.getColumn()))
                        .flatMap(c -> ofColumn(made, c)),
                together(made));
    }

    private Stream<Rule> ofColumn(final RowRule made, final Column c) {
        final String length = String.format(Locale.ROOT, "at most %d characters", c.getLength());
        return Stream.of(
                        c.isNullable() ? null : new SimpleEntry<>("not null", Category.REQUIRED),
                        isUnique(made.getEntity(), c) ? new SimpleEntry<>("unique", Category.SIMPLE) : null,
                        c.getLength() > 0 ? new SimpleEntry<>(length, Category.SIMPLE) : null,
                        c.getReferences() == null ? null
                                : new SimpleEntry<>("a row of " + tableOf(c.getReferences()), Category.PREREQUISITE))
                .filter(Objects::nonNull)
                .map(constraint -> made.rule(made.getEntity().getTable() + "." + c.getColumn(), constraint,
                        Collections.singletonList(c.getColumn())));
    }

    private String tableOf(final String entity) {
        final EntityColumns referenced = saves.columnsOf(entity);
        return referenced == null ? entity : referenced.getTable();
    }

    private static boolean isUnique(final EntityColumns entity, final Column c) {
        return c.isUnique() || entity.getUniqueTogether().contains(Collections.singletonList(c.getColumn()));
    }

    // A unique key over several columns, any of which the body reaches
    private static Stream<Rule> together(final RowRule made) {
        return made.getEntity().getUniqueTogether()
                .stream()
                .filter(columns -> columns.size() > 1 && columns.stream().anyMatch(made.getFields()::containsKey))
                .map(columns -> made.rule(String.format(Locale.ROOT, "%s(%s)", made.getEntity().getTable(),
                        String.join(", ", columns)), new SimpleEntry<>("unique", Category.COMPLEX), columns));
    }

    // Each column a saved row's arguments pair with a value, and the body's fields the value is read from
    private static Map<String, Set<String>> fieldsByColumn(final List<PathTo> saved) {
        final Map<String, Set<String>> fields = new TreeMap<>();
        saved.forEach(p -> EntityColumns.paired(p.getSite().getArguments())
                .forEach((column, value) -> fields.computeIfAbsent(column, ignored -> new TreeSet<>())
                        .addAll(EntityColumns.flowsFrom(value))));
        fields.values().removeIf(Set::isEmpty);
        return fields;
    }

    private static List<List<String>> triggers(final List<PathTo> saved) {
        return TriggerAlternatives.of(saved.stream()
                        .map(PathTo::getConditions)
                        .collect(Collectors.toList()))
                .stream()
                .map(alternative -> RuleReading.once(alternative.stream()))
                .sorted(Comparator.comparing(String::valueOf))
                .collect(Collectors.toList());
    }

    // What every rule on one entity's saved row shares
    @Value
    private static class RowRule {
        EntityColumns entity;
        Map<String, Set<String>> fields;
        int status;
        List<List<String>> triggers;

        Rule rule(final String site, final Map.Entry<String, Category> constraint, final List<String> columns) {
            return Rule.builder()
                    .site(site)
                    .code(constraint.getKey())
                    .arguments(Collections.emptyList())
                    .status(getStatus())
                    .kind(constraint.getValue())
                    .fields(new ArrayList<>(columns.stream()
                            .flatMap(c -> getFields().getOrDefault(c, Collections.emptySet()).stream())
                            .collect(Collectors.toCollection(TreeSet::new))))
                    .triggers(getTriggers())
                    .cases(Collections.emptyList())
                    .decided(Decided.FROM_ANNOTATIONS)
                    .build();
        }
    }
}
