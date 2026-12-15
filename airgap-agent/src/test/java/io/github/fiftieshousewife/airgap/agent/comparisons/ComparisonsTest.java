package io.github.fiftieshousewife.airgap.agent.comparisons;

import static net.bytebuddy.matcher.ElementMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A class rewritten with the probes keeps each comparison it makes in a request the explorer sent, with the name the
// value was read by and the values compared; nothing outside a request; and at most three from one place
class ComparisonsTest {

    @TempDir
    Path folder;

    @Test
    void keepsEachComparisonAnEntityMakesAsItChecksItself() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "local-start");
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
    void keepsNothingOutsideARequest() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "local-start");
        failures(rewritten());
        assertThat(folder.resolve("calls-comparisons.jsonl")).doesNotExist();
    }

    @Test
    void keepsAtMostThreeFromOnePlace() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "local-start");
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

    private static Class<?> rewritten() {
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

    private static void inRequest(final String id, final Sent sent) throws ReflectiveOperationException {
        ServedRequests.open(Path.of("calls.jsonl"), "local-start");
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
