package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.ExpectedRowType;
import java.util.List;
import java.util.Map;

/**
 * The code in a generated test that checks the rows its request wrote: Hamcrest's
 * {@code assertThat(rowsWritten(), containsInAnyOrder(...))} with each row it inserted, updated or deleted and the
 * columns compared, as {@code rowInsertedIn("rates").column("name", equalTo("new"))}; a column filled afresh is
 * compared by its form, as {@code column("created_date", notNullValue())}. MATCHER_ASSERT is Hamcrest's class of
 * {@code assertThat}.
 */
public final class RowsWrittenCode {

    public static final ClassName MATCHER_ASSERT = ClassName.get("org.hamcrest", "MatcherAssert");

    private RowsWrittenCode() {
    }

    /** @param behaviour a kept behaviour, holding its rows written (see RowsWritten) */
    public static CodeBlock expected(final Map<?, ?> behaviour) {
        final List<Map<?, ?>> rows = rowsOf(behaviour);
        return rows.isEmpty() ? CodeBlock.of("") : CodeBlock.builder()
                .add("$T.assertThat(rowsWritten(), $T.containsInAnyOrder($>$>", MATCHER_ASSERT, ColumnForm.MATCHERS)
                .add(rows.stream().map(RowsWrittenCode::row).collect(CodeBlock.joining(",")))
                .add("));\n$<$<").build();
    }

    // rowInsertedIn("rates")
    //         .column("name", equalTo("new"))
    private static CodeBlock row(final Map<?, ?> row) {
        final CodeBlock.Builder code = CodeBlock.builder().add("\n$L($S)$>$>",
                ExpectedRowType.startedBy(String.valueOf(row.get(RowsWritten.CHANGE))), row.get(RowsWritten.TABLE));
        ((Map<?, ?>) row.get(RowsWritten.COLUMNS)).forEach((column, value) -> code.add("\n.column($S, $L)", column,
                compared(value)));
        return code.add("$<$<").build();
    }

    private static CodeBlock compared(final Object value) {
        if (value instanceof ColumnForm) {
            return ((ColumnForm) value).code();
        }
        return value == null ? CodeBlock.of("$T.nullValue()", ColumnForm.MATCHERS)
                : CodeBlock.of("$T.equalTo($S)", ColumnForm.MATCHERS, value);
    }

    private static List<Map<?, ?>> rowsOf(final Map<?, ?> behaviour) {
        return RowsWritten.of(behaviour);
    }
}
