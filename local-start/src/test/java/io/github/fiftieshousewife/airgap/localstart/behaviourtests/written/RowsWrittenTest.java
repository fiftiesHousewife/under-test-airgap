package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A request that met orders 1 and 2, deleted order 1 and cancelled order 2: its test expects order 1 deleted and
// order 2 updated, comparing every column but the key and the time it was placed
class RowsWrittenTest {

    @TempDir
    Path kept;

    @Test
    void expectsEachRowDeletedAndUpdatedByTheColumnsATestCanRepeat() throws IOException {
        saved("orders.csv", "calls-data/shop/orders/1.csv");
        saved("calls-made-columns.jsonl", "calls-made-columns.jsonl");
        final Map<Object, Object> cancelling = new LinkedHashMap<>();
        cancelling.put("data", Collections.singletonList("shop/orders@1-2"));
        cancelling.put("after", Collections.singletonList("shop/orders@3;~made"));
        RowsWritten.addTo(Collections.singletonList(Collections.singletonList(cancelling)), kept.toFile(), "after");
        assertThat(RowsWrittenCode.expected(cancelling).toString()).isEqualTo(resource("expected-rows-written.txt"));
    }

    private static String resource(final String name) throws IOException {
        try (InputStream in = Objects.requireNonNull(RowsWrittenTest.class.getResourceAsStream("orders/" + name))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void saved(final String resource, final String as) throws IOException {
        final Path file = kept.resolve(as);
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        try (InputStream in = Objects.requireNonNull(RowsWrittenTest.class.getResourceAsStream("orders/" + resource))) {
            Files.copy(in, file);
        }
    }
}
