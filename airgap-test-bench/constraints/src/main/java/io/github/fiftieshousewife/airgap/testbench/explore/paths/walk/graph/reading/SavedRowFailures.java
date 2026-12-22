package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.EntityColumns.Column;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// The ways a saved row breaks its table's constraints, each failing with a data integrity violation: a null in a
// column that takes none, and a text longer than its column holds. Only the columns a value from the body may fill
// count; a unique column waits for the run inside the application, which can read the table's rows
final class SavedRowFailures {

    static final String DATA_INTEGRITY = "org/springframework/dao/DataIntegrityViolationException";

    private SavedRowFailures() {
    }

    static List<Failure> of(final EntityColumns columns, final Function<String, Term> valueOf) {
        final Map<String, Term> filled = EntityColumns.paired(columns.values(valueOf));
        final List<Failure> out = new ArrayList<>();
        columns.getColumns()
                .stream()
                .filter(c -> filled.containsKey(c.getColumn()))
                .forEach(c -> out.addAll(of(c, filled.get(c.getColumn()))));
        return out;
    }

    private static List<Failure> of(final Column c, final Term value) {
        final List<Failure> out = new ArrayList<>();
        if (!c.isNullable()) {
            out.add(new Failure(new Condition("==", value, new Const(null)),
                    new Condition("!=", value, new Const(null)), DATA_INTEGRITY));
        }
        if (c.getLength() > 0) {
            final Term length = CallTo.builder()
                    .owner("java/lang/String")
                    .name("length")
                    .descriptor("()I")
                    .receiver(value)
                    .arguments(Collections.emptyList())
                    .build();
            out.add(new Failure(new Condition(">", length, new Const(c.getLength())),
                    new Condition("<=", length, new Const(c.getLength())), DATA_INTEGRITY));
        }
        return out;
    }
}
