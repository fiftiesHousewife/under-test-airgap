package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The code in a generated test that checks the rows its request wrote: before the request, {@code watching} each
 * table it writes; after it, AssertJ's {@code assertThat(rowsWritten()).containsExactlyInAnyOrder} with each row it
 * inserted, updated or deleted and the columns compared, as {@code inserted("tenant/rates").with("name", "new")}.
 * ASSERTIONS is AssertJ's entry point, whose {@code assertThat} such a test imports.
 */
public final class RowsWrittenCode {

    public static final ClassName ASSERTIONS = ClassName.get("org.assertj.core.api", "Assertions");

    private RowsWrittenCode() {
    }

    /** @param behaviour a kept behaviour, holding its rows written (see RowsWritten) */
    public static CodeBlock watching(final Map<?, ?> behaviour) {
        final Set<String> tables = new LinkedHashSet<>();
        rowsOf(behaviour).forEach(row -> tables.add(String.valueOf(row.get(RowsWritten.TABLE))));
        return tables.isEmpty() ? CodeBlock.of("") : CodeBlock.of("watching($L);\n", tables.stream()
                .map(table -> CodeBlock.of("$S", table)).collect(CodeBlock.joining(",$W")));
    }

    /** @param behaviour a kept behaviour, holding its rows written (see RowsWritten) */
    public static CodeBlock expected(final Map<?, ?> behaviour) {
        final List<Map<?, ?>> rows = rowsOf(behaviour);
        return rows.isEmpty() ? CodeBlock.of("") : CodeBlock.builder()
                .add("$T.assertThat(rowsWritten()).containsExactlyInAnyOrder($>$>", ASSERTIONS)
                .add(rows.stream().map(RowsWrittenCode::row).collect(CodeBlock.joining(",")))
                .add(");\n$<$<").build();
    }

    // inserted("tenant/rates")
    //         .with("name", "new")
    private static CodeBlock row(final Map<?, ?> row) {
        final CodeBlock.Builder code = CodeBlock.builder().add("\n$L($S)$>$>", row.get(RowsWritten.CHANGE),
                row.get(RowsWritten.TABLE));
        ((Map<?, ?>) row.get(RowsWritten.COLUMNS)).forEach((column, value) -> code.add("\n.with($S, $S)", column,
                value));
        return code.add("$<$<").build();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<?, ?>> rowsOf(final Map<?, ?> behaviour) {
        final Object rows = behaviour.get(RowsWritten.KEY);
        return rows instanceof List ? (List<Map<?, ?>>) rows : Collections.emptyList();
    }
}
