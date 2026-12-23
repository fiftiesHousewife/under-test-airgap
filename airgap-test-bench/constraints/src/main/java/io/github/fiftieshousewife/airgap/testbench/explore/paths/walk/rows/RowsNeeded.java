package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.Type;

/**
 * The rows a route needs before its request is sent. A row is needed by a find: a call on an application's repository
 * that takes one body field as it is and returns a row, an optional or a list of rows, not a count, a yes or no, or
 * nothing. The field needs a row of the table that repository's entity is kept in where a gate on the route passed the
 * find with the row found and the route went on past it; and on a route to a throw whose last gate passed such a find
 * with the row missing, as the missing row is the throw. A route to a throw whose last gate found the row, as a check
 * that a value is unused, needs none there.
 */
public final class RowsNeeded {

    private static final List<String> NOT_ROWS = Arrays.asList("java/lang/Boolean", "java/lang/Long",
            "java/lang/Integer", "java/lang/Number");
    private final Entities entities;

    /** @param rows the application's mapping of repositories to tables */
    public RowsNeeded(final DbRows rows) {
        this.entities = rows.entities;
    }

    /** @return each field the route needs a row for, with its table, the first gate's kept */
    public Map<String, String> of(final Route route) {
        final List<Passed> gates = route.getGates();
        final int last = isToAThrow(route) ? gates.size() - 1 : gates.size();
        final Stream<Condition> found = gates.subList(0, Math.max(last, 0))
                .stream()
                .map(Passed::getInHandler)
                .filter(c -> c != null && RowTerms.missingRow(c) == null);
        return fieldsOf(Stream.concat(found, missingAt(gates, last)));
    }

    /** @return the field whose missing row the route's throw is, with its table; none for any other route */
    public Map<String, String> missingAtTheThrow(final Route route) {
        return isToAThrow(route) ? fieldsOf(missingAt(route.getGates(), route.getGates().size() - 1))
                : new LinkedHashMap<>();
    }

    private static boolean isToAThrow(final Route route) {
        return route.getEnd().getKind() == NodeKind.THROW;
    }

    private Map<String, String> fieldsOf(final Stream<Condition> conditions) {
        return conditions.flatMap(RowsNeeded::sides)
                .flatMap(Terms::within)
                .filter(CallTo.class::isInstance)
                .map(CallTo.class::cast)
                .filter(RowsNeeded::isFind)
                .flatMap(this::field)
                .collect(Collectors.toMap(
                        Map.Entry::getKey, Map.Entry::getValue, (first, ignoredLater) -> first, LinkedHashMap::new));
    }

    // The gate's condition where it is a row found missing
    private static Stream<Condition> missingAt(final List<Passed> gates, final int at) {
        return at >= 0 && at < gates.size()
                ? Stream.of(gates.get(at).getInHandler()).filter(c -> c != null && RowTerms.missingRow(c) != null)
                : Stream.empty();
    }

    // A repository's call of one argument that returns an object other than a count or a yes or no
    private static boolean isFind(final CallTo call) {
        final Type returned = Type.getReturnType(call.getDescriptor());
        return call.isOnRepository()
                && call.getArguments().size() == 1
                && returned.getSort() == Type.OBJECT
                && !NOT_ROWS.contains(returned.getInternalName());
    }

    private static Stream<Term> sides(final Condition c) {
        return Stream.of(c.getLeft(), c.getRight()).filter(Objects::nonNull);
    }

    private Stream<Map.Entry<String, String>> field(final CallTo find) {
        final String entity = entities.entityOf(find.getOwner());
        final String table = entity == null ? null : entities.table(entity);
        final String field = RowTerms.asSent(find.getArguments().get(0));
        return table == null || field == null ? Stream.empty()
                : Stream.of(new SimpleImmutableEntry<>(field, table));
    }
}
