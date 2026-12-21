package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The state a row must be in: each method of the row's entity a site's condition calls on the row found, or each
// field of the entity it reads from the row, with the outcome that keeps the site from firing, and the columns that
// outcome needs
final class RowStates {

    private static final int DEEPEST_CLASS = 10;
    private final Prerequisites prerequisites;
    private final DbRows rows;
    private final RowColumns columns;

    RowStates(final Prerequisites prerequisites) {
        this.prerequisites = prerequisites;
        this.rows = prerequisites.dbRows();
        this.columns = new RowColumns(rows);
    }

    Prerequisite of(final List<PathTo> paths, final Lookup lookup) {
        final List<Condition> onRow = conditions(paths, lookup);
        return Prerequisite.builder()
                .field(lookup.field)
                .entity(lookup.entity)
                .table(rows.entities.table(lookup.entity))
                .state(onRow.stream()
                        .map(RowStates::describe)
                        .distinct()
                        .collect(Collectors.toList()))
                .columns(onRow.stream()
                        .flatMap(c -> columns.of(lookup.entity, c))
                        .collect(LinkedHashMap::new, (m, e) -> m.put(e.getKey(), e.getValue()), Map::putAll))
                .build();
    }

    // The conditions on the row that make a site fire, on paths whose other conditions may hold, each one every site
    // needs the same way
    List<Condition> conditions(final List<PathTo> paths, final Lookup lookup) {
        return oneWayOnly(paths.stream()
                .flatMap(p -> p.getConditions()
                        .stream()
                        .filter(c -> calledOnRow(c, lookup) && prerequisites.othersMayHold(p, c)))
                .collect(Collectors.toList()));
    }

    // A condition on a method or field that one site needs one way and another the other way depends on more than the
    // row, so it isn't a state the row can be made in
    private static List<Condition> oneWayOnly(final List<Condition> onRow) {
        final Map<String, Set<String>> ways = onRow.stream()
                .collect(Collectors.groupingBy(RowStates::subject,
                        Collectors.mapping(RowStates::describe, Collectors.toSet())));
        return onRow.stream()
                .filter(c -> ways.get(subject(c)).size() == 1)
                .collect(Collectors.toList());
    }

    // A condition on what the row found holds: a method of its entity called with no arguments on the row, or one of
    // the entity's own fields read from the row
    private boolean calledOnRow(final Condition c, final Lookup lookup) {
        final Term left = c.getLeft();
        if (left instanceof FieldRead) {
            return declares(lookup.entity, ((FieldRead) left).getField())
                    && RowTerms.isRow(((FieldRead) left).getReceiver(), t -> findsRowBy(t, lookup));
        }
        return left instanceof CallTo && isOwnQuestion((CallTo) left, lookup.entity)
                && RowTerms.isRow(((CallTo) left).getReceiver(), t -> findsRowBy(t, lookup));
    }

    // A method of the entity's that takes no arguments
    private static boolean isOwnQuestion(final CallTo call, final String entity) {
        return call.getOwner().equals(entity) && call.getArguments().isEmpty();
    }

    private boolean findsRowBy(final CallTo t, final Lookup lookup) {
        return lookup.entity.equals(rows.entities.entityOf(t.getOwner()))
                && t.getArguments()
                        .stream()
                        .anyMatch(x -> lookup.field.equals(RowTerms.asSent(x)));
    }

    // Whether the entity, or a class it extends, declares the field
    private boolean declares(final String entity, final String field) {
        return Stream.iterate(rows.walker().node(entity), n -> n == null || n.superName == null
                        ? null : rows.walker().node(n.superName))
                .limit(DEEPEST_CLASS)
                .filter(Objects::nonNull)
                .anyMatch(n -> n.fields != null && n.fields.stream().anyMatch(f -> f.name.equals(field)));
    }

    private static String subject(final Condition c) {
        return c.getLeft() instanceof FieldRead
                ? ((FieldRead) c.getLeft()).getField()
                : ((CallTo) c.getLeft()).getName() + "()";
    }

    private static String describe(final Condition c) {
        final String call = subject(c);
        if (c.getRight() instanceof Const && ((Const) c.getRight()).getValue() == null) {
            return call + ("==".equals(c.getOperator()) ? " is set" : " is null");
        }
        return RowTerms.againstZero(c) ? call + " is " + RowTerms.isTrue(c)
                : call + " not " + c.getOperator() + " " + c.getRight();
    }
}
