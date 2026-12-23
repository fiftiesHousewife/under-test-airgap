package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GraphLoopTest {

    @Test
    @DisplayName("Goes on from each edit whose request passes the throw, until one gets a 2xx")
    void goesOnFromEachEditThatPassesTheThrow() throws IOException {
        final List<Map<String, Object>> logged = new ArrayList<>();
        GraphLoop.builder()
                .sending(GraphLoopTest::sent)
                .near((body, ignoredFault) -> Arrays.asList(edit("same", body, "stays"), edit("next", body, "x")))
                .log(logged::add)
                .build()
                .run(Collections.singletonMap("step", ""));
        assertThat(logged.stream()
                        .map(line -> line.get("edit") + " " + line.get("status"))
                        .collect(Collectors.toList()))
                .containsExactly("first 400", "same 400", "next 400", "same 400", "next 201");
    }

    @Test
    @DisplayName("Stops where no edit's request passes the throw, each edit at that throw sent once")
    void stopsWhereNoEditPasses() throws IOException {
        final List<Map<String, Object>> logged = new ArrayList<>();
        GraphLoop.builder()
                .sending(ignoredBody -> new GraphSent("r", 400, "", new Fault("", "Refused", "a.B.c:1")))
                .near((body, ignoredFault) -> Arrays.asList(edit("one", body, "a"), edit("two", body, "b")))
                .log(logged::add)
                .build()
                .run(Collections.singletonMap("step", ""));
        assertThat(logged).hasSize(3);
    }

    // The body's step is how many edits that pass it holds: a 2xx at two, else a throw at a line of that number
    private static GraphSent sent(final Map<String, Object> body) {
        final String step = String.valueOf(body.get("step"));
        final int passed = step.replace("stays", "").length();
        return passed >= 2 ? new GraphSent("r", 201, "{}", null)
                : new GraphSent("r", 400, "", new Fault("", "Refused", "a.B.c:" + passed));
    }

    private static Map.Entry<String, Map<String, Object>> edit(final String name, final Map<String, Object> body,
            final String added) {
        return new AbstractMap.SimpleEntry<>(name, Collections.singletonMap("step",
                String.valueOf(body.get("step")) + added));
    }
}
