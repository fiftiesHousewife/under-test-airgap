package io.github.fiftieshousewife.airgap.agent.comparisons;

import static net.bytebuddy.matcher.ElementMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.IOException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A class rewritten with the probes keeps each comparison it makes in a request the explorer sent, with the name the
// value was read by and the values compared; nothing outside a request; and at most three from one place
class ComparisonsTest {

    static {
        ServedRequests.whenEnded(Comparisons::ended);
    }

    @TempDir
    Path folder;

    @Test
    void keepsEachComparisonAnEntityMakesAsItChecksItself() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = rewritten();
        inRequest("r1", () -> failures(rewritten));
        assertThat(String.join("\n", kept())).contains(
                "\"id\":\"r1\"",
                "\"kind\":\"equals\",\"read\":\"strategyCode\",\"values\":[\"standard\",\"advanced-strategy\"]",
                "\"kind\":\"ints\",\"read\":\"size\",\"values\":[\"1\",\"12\"]",
                "\"kind\":\"branch\",\"read\":\"isActive\",\"values\":[\"false\"]",
                "\"kind\":\"valueOf\",\"values\":[null,\"LOAN\"],\"among\":[\"CLIENT\",\"GROUP\"]",
                "\"kind\":\"index\",\"read\":\"values\",\"values\":[\"5\",\"2\"]");
    }

    @Test
    @DisplayName("Keeps a date's comparison with another: a date of java.time as its ISO text, a Date as its instant")
    void keepsEachComparisonOfTwoDates() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = rewritten();
        inRequest("r3", () -> {
            final Object product = rewritten.getConstructor(String.class, List.class, boolean.class)
                    .newInstance("standard", Collections.emptyList(), false);
            rewritten.getMethod("dated", LocalDate.class, Date.class)
                    .invoke(product, LocalDate.of(2026, 2, 1), new Date(86_400_000L));
        });
        assertThat(String.join("\n", kept())).contains(
                "\"kind\":\"isBefore\",\"read\":\"OPENED\",\"values\":[\"2026-02-01\",\"2026-01-01\"]",
                "\"kind\":\"after\"",
                "\"values\":[\"1970-01-02T00:00:00Z\",\"1970-01-01T00:00:00Z\"]");
    }

    @Test
    @DisplayName("Keeps compareTo of two amounts, and compareToIgnoreCase of two texts, with both values")
    void keepsEachOrderingOfTwoValues() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = rewritten();
        inRequest("r4", () -> {
            final Object product = rewritten.getConstructor(String.class, List.class, boolean.class)
                    .newInstance("standard", Collections.emptyList(), false);
            rewritten.getMethod("ranked", BigDecimal.class, String.class)
                    .invoke(product, new BigDecimal("5.25"), "Alpha");
        });
        assertThat(String.join("\n", kept())).contains(
                "\"kind\":\"compareTo\",\"read\":\"ZERO\",\"values\":[\"5.25\",\"0\"]",
                "\"kind\":\"compareToIgnoreCase\"",
                "\"values\":[\"Alpha\",\"M\"]");
    }

    @Test
    void keepsNothingOutsideARequest() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        failures(rewritten());
        assertThat(folder.resolve("calls-comparisons.jsonl")).doesNotExist();
    }

    @Test
    void keepsAtMostThreeFromOnePlace() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> rewritten = rewritten();
        inRequest("r2", () -> {
            for (int each = 0; each < 5; each++) {
                failures(rewritten);
            }
        });
        assertThat(kept()).filteredOn(line -> line.contains("\"kind\":\"equals\"")).hasSize(3);
    }

    private List<String> kept() throws IOException {
        return Files.readAllLines(folder.resolve("calls-comparisons.jsonl"), StandardCharsets.UTF_8);
    }

    static Class<?> rewritten() {
        return new ByteBuddy().redefine(Product.class)
                .visit(new AsmVisitorWrapper.ForDeclaredMethods().invokable(any(), new ComparisonProbes())).make()
                .load(ComparisonsTest.class.getClassLoader(), ClassLoadingStrategy.Default.CHILD_FIRST)
                .getLoaded();
    }

    // The product sent with the standard strategy, one allocation and not active checked, with an entity of LOAN and
    // a place of 5
    private static void failures(final Class<?> rewritten) throws ReflectiveOperationException {
        final Object product = rewritten.getConstructor(String.class, List.class, boolean.class)
                .newInstance("standard", Collections.singletonList("rule"), false);
        final Method failures = rewritten.getMethod("failures", String.class, int.class);
        assertThat(Arrays.asList(failures.invoke(product, "LOAN", 5))).isNotEmpty();
    }

    static void inRequest(final String id, final Sent sent) throws ReflectiveOperationException {
        ServedRequests.open(Path.of("calls.jsonl"), "test-bench");
        ServedRequests.entered(new Request(id));
        try {
            sent.run();
        } finally {
            ServedRequests.left(null);
        }
    }

    interface Sent {
        void run() throws ReflectiveOperationException;
    }

    public static final class Request {

        private final String id;

        Request(final String id) {
            this.id = id;
        }

        public String getHeader(final String name) {
            return ServedRequests.ID_HEADER.equals(name) ? id : null;
        }
    }
}
