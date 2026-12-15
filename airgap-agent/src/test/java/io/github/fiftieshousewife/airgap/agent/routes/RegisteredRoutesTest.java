package io.github.fiftieshousewife.airgap.agent.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Routes go beside the report, as <report>-routes.jsonl, one line each and each line once, only in a test bench run.
class RegisteredRoutesTest {

    private static final Route SEARCH = Route.builder().framework("spring-mvc").method("GET").path("/search")
            .field("name").handler("example.Shop.search").build();
    private static final Route ORDERS = Route.builder().framework("spring-mvc").method("*").path("/orders.do")
            .handler("example.Orders").build();

    @Test
    void writesEachRouteOnceBesideATestBenchRunsReportInPlaceOfAnEarlierStarts(@TempDir final Path folder)
            throws IOException {
        RegisteredRoutes.open(folder.resolve("calls.jsonl"), "test-bench");
        final File routes = folder.resolve("calls-routes.jsonl").toFile();
        Files.write(routes.toPath(), Arrays.asList("{\"method\":\"GET\",\"path\":\"/from-an-earlier-start\"}"),
                StandardCharsets.UTF_8);
        RegisteredRoutes.write(routes, Arrays.asList(SEARCH, ORDERS));
        RegisteredRoutes.write(routes, Arrays.asList(SEARCH));
        assertThat(Files.readAllLines(routes.toPath(), StandardCharsets.UTF_8))
                .containsExactly(SEARCH.line(), ORDERS.line());
    }

    @Test
    void keepsNoRoutesOutsideATestBench(@TempDir final Path folder) {
        RegisteredRoutes.open(folder.resolve("calls.jsonl"), "test");
        RegisteredRoutes.springMvc(new Object());
        RegisteredRoutes.open(folder.resolve("calls.jsonl"), "test-bench");
        RegisteredRoutes.springMvc(new Object());
        assertAll(
                () -> assertThat(folder.resolve("calls-routes.jsonl")).exists().isEmptyFile(),
                () -> assertThat(folder.toFile().list()).containsExactly("calls-routes.jsonl"));
    }
}
