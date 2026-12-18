package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

// The comparisons a call on the test's Product made, rewritten by the probes, in a request the explorer sent
final class ProductCalls {

    private ProductCalls() {
    }

    static List<String> comparisonsOf(final Path folder, final Call call)
            throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = ComparisonsTest.rewritten();
        ComparisonsTest.inRequest("r5", () -> call.on(rewritten, rewritten
                .getConstructor(String.class, List.class, boolean.class)
                .newInstance("standard", Collections.emptyList(), false)));
        return Files.readAllLines(folder.resolve("calls-comparisons.jsonl"), StandardCharsets.UTF_8);
    }

    interface Call {
        void on(Class<?> product, Object made) throws ReflectiveOperationException;
    }
}
