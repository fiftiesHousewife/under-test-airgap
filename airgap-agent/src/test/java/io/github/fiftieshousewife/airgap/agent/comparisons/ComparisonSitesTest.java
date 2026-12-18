package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("Each comparison is kept with which comparison of its method it is, so two on one line are told apart")
class ComparisonSitesTest {

    static {
        ServedRequests.whenEnded(Comparisons::ended);
    }

    @TempDir
    Path folder;

    @Test
    @DisplayName("A branch on a getter and a null check on one line are kept at one line, as two comparisons")
    void keepsTwoComparisonsOnOneLineApart() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = ComparisonsTest.rewritten();
        ComparisonsTest.inRequest("r5", () -> {
            final Object product = rewritten.getConstructor(String.class, List.class, boolean.class)
                    .newInstance("standard", Collections.emptyList(), false);
            rewritten.getMethod("checked", String.class).invoke(product, (Object) null);
        });

        assertThat(Files.readAllLines(folder.resolve("calls-comparisons.jsonl"), StandardCharsets.UTF_8).stream()
                        .filter(line -> line.contains("Product.checked:"))
                        .map(line -> line.replaceAll(".*(\"at\":\"[^\"]*\",\"comparison\":\\d+,\"kind\":\"\\w+\").*",
                                "$1").replaceAll("\"at\":\"[^\"]*:", "line:"))
                        .collect(Collectors.toList()))
                .containsExactly(
                        "line:68\",\"comparison\":0,\"kind\":\"branch\"",
                        "line:68\",\"comparison\":1,\"kind\":\"null\"");
    }
}
