package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.AbstractMap.SimpleEntry;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.objectweb.asm.tree.ClassNode;

// The columns a row's state needs: where the condition reads one of the row's fields, or calls a method of the
// entity that compares one with a constant, the column and the value it must hold
final class RowColumns {

    private final DbRows rows;

    RowColumns(final DbRows rows) {
        this.rows = rows;
    }

    Stream<Map.Entry<String, Object>> of(final String entity, final Condition c) {
        return c.getLeft() instanceof FieldRead
                ? fieldColumn(entity, c)
                : returned(entity, (CallTo) c.getLeft(), RowTerms.isTrue(c));
    }

    // A field of the row compared with a constant: the value it must not hold, or, against zero, true
    private Stream<Map.Entry<String, Object>> fieldColumn(final String entity, final Condition c) {
        final String column = columnOf(entity, ((FieldRead) c.getLeft()).getField());
        if (!(c.getRight() instanceof Const)) {
            return Stream.empty();
        }
        if ("!=".equals(c.getOperator())) {
            return Stream.of(new SimpleEntry<>(column, ((Const) c.getRight()).getValue()));
        }
        return RowTerms.againstZero(c) ? Stream.of(new SimpleEntry<>(column, true)) : Stream.empty();
    }

    private Stream<Map.Entry<String, Object>> returned(final String entity, final CallTo method, final boolean wanted) {
        final MethodRef read = new MethodRef(method.getOwner(), method.getName(), method.getDescriptor());
        final MethodSummary s = rows.walker().summary(read, 0);
        final Term returned = s == null ? null : s.getReturned();
        if (isGated(returned)) {
            return whenReturned(entity, (Merge) returned, wanted);
        }
        if (returned instanceof Operation) {
            final Operation o = (Operation) returned;
            return column(entity, new Condition(wanted ? o.getOperator() : negated(o.getOperator()), o.getLeft(),
                    o.getRight()));
        }
        return Stream.empty();
    }

    private static boolean isGated(final Term returned) {
        return returned instanceof Merge && ((Merge) returned).getWhen() != null;
    }

    // The columns of the first way the method returns the outcome wanted
    private Stream<Map.Entry<String, Object>> whenReturned(final String entity, final Merge m, final boolean wanted) {
        return IntStream.range(0, m.getValues().size())
                .filter(i -> isOutcome(m.getValues().get(i), wanted) && !m.getWhen().get(i).isEmpty())
                .boxed()
                .flatMap(i -> m.getWhen().get(i).get(0).stream())
                .flatMap(c -> column(entity, c));
    }

    private Stream<Map.Entry<String, Object>> column(final String entity, final Condition c) {
        if (!"==".equals(c.getOperator()) || !(c.getLeft() instanceof FieldRead) || !(c.getRight() instanceof Const)
                || !(((FieldRead) c.getLeft()).getReceiver() instanceof Param)) {
            return Stream.empty();
        }
        return Stream.of(new SimpleEntry<>(columnOf(entity, ((FieldRead) c.getLeft()).getField()),
                ((Const) c.getRight()).getValue()));
    }

    private String columnOf(final String entity, final String field) {
        final ClassNode n = rows.walker().node(entity);
        return n == null || n.fields == null ? field : n.fields.stream()
                .filter(f -> f.name.equals(field))
                .map(f -> Entities.annotationValue(f.visibleAnnotations, "Ljakarta/persistence/Column;", "name"))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(field);
    }

    private static boolean isOutcome(final Term value, final boolean wanted) {
        if (!(value instanceof Const)) {
            return false;
        }
        final Object v = ((Const) value).getValue();
        return v instanceof Boolean ? (Boolean) v == wanted : v instanceof Number && RowTerms.isZero(v) != wanted;
    }

    private static String negated(final String operator) {
        return "==".equals(operator) ? "!=" : "!=".equals(operator) ? "==" : operator;
    }
}
