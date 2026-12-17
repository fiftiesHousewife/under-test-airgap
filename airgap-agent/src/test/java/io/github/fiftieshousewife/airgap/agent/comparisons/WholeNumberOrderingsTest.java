package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WholeNumberOrderingsTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("Keeps two whole numbers ordered as intOrder, as a check that an id is above zero orders them")
    void keepsAnOrderingOfTwoWholeNumbersApartFromAnEquality() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = ComparisonsTest.rewritten();
        ComparisonsTest.inRequest("r5", () -> {
            final Object product = rewritten.getConstructor(String.class, List.class, boolean.class)
                    .newInstance("standard", Collections.emptyList(), false);
            rewritten.getMethod("counted", int.class).invoke(product, 6_268_439);
        });
        assertThat(String.join("\n", Files.readAllLines(folder.resolve("calls-comparisons.jsonl"),
                StandardCharsets.UTF_8))).contains("\"kind\":\"intOrder\"", "\"values\":[\"6268439\",\"1\"]");
    }
}
