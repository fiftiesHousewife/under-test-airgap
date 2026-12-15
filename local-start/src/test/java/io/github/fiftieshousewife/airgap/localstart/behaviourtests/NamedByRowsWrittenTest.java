package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A test is named for the rows it checks, though its request sent no statement no earlier request had: the rows its
// request wrote are known before the tests are named
class NamedByRowsWrittenTest {

    private static final String CANCELLING = "{\"method\":\"POST\",\"address\":\"/orders/2/cancel\",\"values\":{},"
            + "\"given\":[],\"status\":200,\"ended_at\":\"/orders/2/cancel\",\"statements\":[],"
            + "\"writes\":[\"orders\"],\"data\":[\"shop/orders@1-2\"]}";
    private static final String LISTING = "{\"method\":\"GET\",\"address\":\"/orders\",\"values\":{},\"given\":[],"
            + "\"status\":200,\"ended_at\":\"/orders\",\"statements\":[],\"data\":[\"shop/orders@3\"]}";

    private static void saved(final Path folder, final String resource, final String as) throws IOException {
        final Path file = folder.resolve(as);
        Files.createDirectories(Objects.requireNonNull(file.getParent()));
        try (InputStream in = Objects.requireNonNull(NamedByRowsWrittenTest.class
                .getResourceAsStream("written/orders/" + resource))) {
            Files.copy(in, file);
        }
    }

    @Test
    void namesTheTestForTheRowsItChecks(@TempDir final Path folder) throws IOException {
        saved(folder, "orders.csv", "calls-data/shop/orders/1.csv");
        saved(folder, "calls-made-columns.jsonl", "calls-made-columns.jsonl");
        final Map<String, String> sources = BehaviourTestsTest.written(folder, CANCELLING, LISTING);
        assertThat(String.join("\n", sources.values())).contains("updates a row in the orders table")
                .doesNotContain("writes no row");
    }
}
