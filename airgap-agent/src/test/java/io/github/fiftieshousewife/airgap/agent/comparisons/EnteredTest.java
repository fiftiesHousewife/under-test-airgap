package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnteredTest {

    @TempDir
    Path folder;

    @BeforeAll
    static void listen() {
        ServedRequests.whenEnded(Entered::ended);
    }

    @BeforeEach
    void open() {
        Entered.open(folder.resolve("calls.jsonl"), "test-bench");
    }

    @Test
    @DisplayName("A request's methods entered are one line as it ends, each with its class and descriptor")
    void keepsTheMethodsARequestEntered() throws IOException, ReflectiveOperationException {
        final Class<?> rewritten = ComparisonsTest.rewritten(Product.class);
        ComparisonsTest.inRequest("e1", () -> rewritten.getConstructor(String.class, List.class, boolean.class)
                .newInstance("standard", Collections.emptyList(), false));
        assertThat(Files.readAllLines(folder.resolve("calls-entered.jsonl"), StandardCharsets.UTF_8))
                .containsExactly(String.format(Locale.ROOT, "{\"id\":\"e1\",\"methods\":[\"%s.<init>(Ljava/lang/String;"
                        + "Ljava/util/List;Z)V\"]}", Product.class.getName()));
    }

    @Test
    @DisplayName("Methods run outside a request the explorer sent are kept for none")
    void keepsNothingOutsideARequest() throws ReflectiveOperationException {
        ComparisonsTest.rewritten(Product.class).getConstructor(String.class, List.class, boolean.class)
                .newInstance("standard", Collections.emptyList(), false);
        assertThat(folder.resolve("calls-entered.jsonl")).doesNotExist();
    }
}
