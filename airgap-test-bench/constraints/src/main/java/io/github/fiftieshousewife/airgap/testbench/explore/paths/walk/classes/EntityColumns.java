package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.Value;

/** An entity's table and its mapped fields' columns, with the constraints its annotations declare. */
@Value
public class EntityColumns {
    String entity;
    String table;
    List<Column> columns;
    List<List<String>> uniqueTogether;

    /** A mapped field's column, and what the annotations declare of it; a length of 0 declares none. */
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
     * @param value a column's value at the handler
     * @return the body's fields the value flows from: each branch's, and none where it is a field path reading
     *     couldn't follow or an object made from the body, whose fields are not the column's
     */
    public static Set<String> flowsFrom(final Term value) {
        final Set<String> fields = new TreeSet<>();
        if (value instanceof Merge) {
            ((Merge) value).getValues().forEach(branch -> fields.addAll(flowsFrom(branch)));
        } else if (!isUnfollowed(value) && !isMade(value)) {
            BodyPaths.collect(value, fields, 0);
        }
        return fields;
    }

    private static boolean isUnfollowed(final Term value) {
        return value instanceof FieldRead && !(((FieldRead) value).getReceiver() instanceof Param);
    }

    private static boolean isMade(final Term value) {
        return value instanceof CallTo && "<init>".equals(((CallTo) value).getName());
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
