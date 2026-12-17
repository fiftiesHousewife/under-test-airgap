package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OutcomesTest {

    @TempDir
    Path folder;

    private Class<?> rewritten;

    @BeforeEach
    void rewrite() {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        rewritten = ComparisonsTest.rewritten();
    }

    @Test
    @DisplayName("Keeps a remainder checked against zero, with the relation the jump tests and whether it held")
    void keepsARemainderAgainstZero() throws IOException, ReflectiveOperationException {
        call("multiple", new Class<?>[] {int.class, int.class}, 6, 4);
        assertThat(kept()).contains("\"kind\":\"zero\"",
                "\"values\":[\"2\",\"0\"],\"relation\":\"ne\",\"outcome\":\"true\"");
    }

    @Test
    @DisplayName("Keeps a null check, with the value shown as null")
    void keepsANullCheck() throws IOException, ReflectiveOperationException {
        call("required", new Class<?>[] {String.class}, (Object) null);
        assertThat(kept()).contains(
                "\"kind\":\"null\",\"values\":[null],\"relation\":\"nonnull\",\"outcome\":\"false\"");
    }

    @Test
    @DisplayName("Keeps an equals that found the value, with true as its outcome")
    void keepsAnEqualsThatFound() throws IOException, ReflectiveOperationException {
        call("failures", new Class<?>[] {String.class, int.class}, "CLIENT", 1);
        assertThat(kept()).contains("\"values\":[\"advanced-strategy\",\"advanced-strategy\"],\"outcome\":\"true\"");
    }

    @Test
    @DisplayName("Keeps Enum.valueOf that found a constant as found, and one that threw as threw")
    void keepsALookupByNameFoundAndThrown() throws IOException, ReflectiveOperationException {
        call("typed", new Class<?>[] {String.class}, "CLIENT");
        call("typed", new Class<?>[] {String.class}, "LOAN");
        assertThat(kept()).contains(
                "\"values\":[null,\"CLIENT\"],\"among\":[\"CLIENT\",\"GROUP\"],\"outcome\":\"found\"",
                "\"values\":[null,\"LOAN\"],\"among\":[\"CLIENT\",\"GROUP\"],\"outcome\":\"threw\"");
    }

    @Test
    @DisplayName("Keeps a date's comparison with its boolean result and compareTo with its sign")
    void keepsTheResultOfDatesAndOrderings() throws IOException, ReflectiveOperationException {
        call("dated", new Class<?>[] {LocalDate.class, Date.class}, LocalDate.of(2025, 2, 1), new Date(0));
        call("ranked", new Class<?>[] {BigDecimal.class, String.class}, new BigDecimal("5.25"), "Alpha");
        assertThat(kept()).contains("\"values\":[\"2025-02-01\",\"2026-01-01\"],\"outcome\":\"true\"",
                "\"values\":[\"5.25\",\"0\"],\"outcome\":\"1\"");
    }

    @Test
    @DisplayName("Keeps no jump on the result of a comparing call, whose own line holds its outcome")
    void keepsNoJumpOnACallsResult() throws IOException, ReflectiveOperationException {
        call("failures", new Class<?>[] {String.class, int.class}, "CLIENT", 1);
        assertThat(kept()).doesNotContain("\"kind\":\"zero\"");
    }

    private void call(final String method, final Class<?>[] types, final Object... arguments)
            throws ReflectiveOperationException {
        ComparisonsTest.inRequest("r9", () -> {
            final Object product = rewritten.getConstructor(String.class, List.class, boolean.class)
                    .newInstance("advanced-strategy", Collections.emptyList(), false);
            rewritten.getMethod(method, types).invoke(product, arguments);
        });
    }

    private String kept() throws IOException {
        return String.join("\n",
                Files.readAllLines(folder.resolve("calls-comparisons.jsonl"), StandardCharsets.UTF_8));
    }
}
