package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.Value;

/** An entity's table and its mapped fields' columns, with the constraints its annotations, or the catalog, declare. */
@Value
public class EntityColumns {
    String entity;
    String table;
    List<Column> columns;
    List<List<String>> uniqueTogether;

    /**
     * A mapped field's column and what its source declares of it: a length of 0 declares none, and the table a join
     * column refers to.
     */
    @Value
    @Builder
    public static class Column {
        String field;
        String column;
        boolean nullable;
        boolean unique;
        int length;
        String references;
    }

    /**
     * @param valueOf the value a field of the saved row holds
     * @return each column whose value the body may hold, as the column's name and then its value
     */
    public List<Term> values(final Function<String, Term> valueOf) {
        return columns.stream()
                .flatMap(c -> pair(c, valueOf.apply(c.getField())))
                .collect(Collectors.toList());
    }

    /** @return each column a saved row's arguments pair with a value, and the value */
    public static Map<String, Term> paired(final List<Term> arguments) {
        final Map<String, Term> out = new LinkedHashMap<>();
        for (int k = 0; k + 1 < arguments.size(); k += 2) {
            out.put(String.valueOf(((Const) arguments.get(k)).getValue()), arguments.get(k + 1));
        }
        return out;
    }

    /**
     * @param arguments a saved row's site's arguments, each column and then its value
     * @param isEntity whether a class, by its internal name, is an entity
     * @return each column and the body's fields its value flows from, for the columns any reaches
     */
    public static Map<String, Set<String>> bodyFields(final List<Term> arguments, final Predicate<String> isEntity) {
        final ColumnFlows flows = new ColumnFlows(isEntity);
        final Map<String, Set<String>> fields = new TreeMap<>();
        paired(arguments).forEach((column, value) -> {
            final Set<String> read = flows.of(value);
            if (!read.isEmpty()) {
                fields.computeIfAbsent(column, ignored -> new TreeSet<>()).addAll(read);
            }
        });
        return fields;
    }

    private static Stream<Term> pair(final Column c, final Term value) {
        return mayHoldTheBody(value) ? Stream.of(new Const(c.getColumn()), value) : Stream.empty();
    }

    // A value read from the body, or from a parameter, which the caller may pass the body's value in
    private static boolean mayHoldTheBody(final Term value) {
        return value != null
                && (BodyPaths.mentionsBody(value) || Terms.within(value).anyMatch(Param.class::isInstance));
    }
}
