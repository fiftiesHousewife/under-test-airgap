package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.RowSaves;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The database's rules on the rows an endpoint saves: each constraint on a column whose value the body holds, with the
 * body's fields the value is read from and the conditions the row is saved under. The constraints are the database's
 * catalog's where it is read and holds the row's table, else the entity's annotations'; the annotations map each field
 * to its column either way, and where both are read each difference between them is listed.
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
     * @return the tables of the rows it saves, whose catalog is read
     */
    public Set<String> tables(final List<PathTo> paths) {
        return savedRows(paths).keySet()
                .stream()
                .map(saves::columnsOf)
                .filter(Objects::nonNull)
                .map(EntityColumns::getTable)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * @param paths an endpoint's paths, the rows it saves among them
     * @param catalog the stand-in database's catalog of those rows' tables, or null where none is read
     * @return a rule for each constraint on a column of a saved row that the body's fields reach
     */
    public List<Rule> of(final List<PathTo> paths, final Catalog catalog) {
        return savedRows(paths).entrySet()
                .stream()
                .flatMap(saved -> rulesOf(saves.columnsOf(saved.getKey()), saved.getValue(), catalog))
                .collect(Collectors.toList());
    }

    /**
     * @param paths an endpoint's paths, the rows it saves among them
     * @param catalog the stand-in database's catalog of those rows' tables
     * @return each difference between the annotations and the catalog on a saved row's columns the body reaches
     */
    public List<String> disagreements(final List<PathTo> paths, final Catalog catalog) {
        final List<String> out = new ArrayList<>();
        savedRows(paths).forEach((entity, saved) -> {
            final EntityColumns annotated = saves.columnsOf(entity);
            final EntityColumns inCatalog = inCatalog(annotated, catalog);
            if (inCatalog != null) {
                out.addAll(Disagreements.between(annotated, inCatalog,
                        new ArrayList<>(fieldsByColumn(saved).keySet())));
            }
        });
        return out;
    }

    private static Map<String, List<PathTo>> savedRows(final List<PathTo> paths) {
        return paths.stream()
                .filter(p -> Site.ROW_SAVED.equals(p.getSite().getKind()))
                .collect(Collectors.groupingBy(p -> String.valueOf(((Const) p.getSite().getCode()).getValue()),
                        TreeMap::new, Collectors.toList()));
    }

    private Stream<Rule> rulesOf(final EntityColumns annotated, final List<PathTo> saved, final Catalog catalog) {
        if (annotated == null) {
            return Stream.empty();
        }
        final EntityColumns inCatalog = inCatalog(annotated, catalog);
        return SavedRow.builder()
                .entity(inCatalog == null ? annotated : inCatalog)
                .fields(fieldsByColumn(saved))
                .status(walker.outcomes().statusOf(saved.get(0).getSite().exception()))
                .triggers(triggers(saved))
                .decided(inCatalog == null ? Decided.FROM_ANNOTATIONS : Decided.FROM_CATALOG)
                .build()
                .rules();
    }

    private static EntityColumns inCatalog(final EntityColumns annotated, final Catalog catalog) {
        return catalog == null || annotated == null ? null : CatalogColumns.of(annotated, catalog);
    }

    // Each column a saved row's arguments pair with a value, and the body's fields the value is read from
    private Map<String, Set<String>> fieldsByColumn(final List<PathTo> saved) {
        final Map<String, Set<String>> fields = new TreeMap<>();
        saved.forEach(p -> EntityColumns.bodyFields(p.getSite().getArguments(), e -> saves.columnsOf(e) != null)
                .forEach((column, read) -> fields.computeIfAbsent(column, ignored -> new TreeSet<>()).addAll(read)));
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
}
