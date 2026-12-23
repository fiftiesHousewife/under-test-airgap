package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GraphLoopTest {

    @Test
    @DisplayName("Goes on from each edit that gets further until one gets a 2xx, an edit that got no further last")
    void goesOnFromEachEditThatPassesTheThrow() throws IOException {
        final List<String> sent = sentEdits(GraphLoopTest::sent,
                (body, ignoredSent) -> Arrays.asList(edit("same", body, "stays"), edit("next", body, "x")));
        assertThat(sent).containsExactly("first 400", "same 400", "next 400", "next 201");
    }

    @Test
    @DisplayName("Stops where no edit's request passes the throw, each edit at that throw sent once")
    void stopsWhereNoEditPasses() throws IOException {
        final List<String> sent = sentEdits(
                ignoredBody -> new GraphSent("r", 400, "", new Fault("", "Refused", "a.B.c:1"), 0),
                (body, ignoredSent) -> Arrays.asList(edit("one", body, "a"), edit("two", body, "b")));
        assertThat(sent).hasSize(3);
    }

    @Test
    @DisplayName("Where no edit gets further, the edits left at the request before are tried")
    void goesBackWhereNoEditGetsFurther() throws IOException {
        final List<String> sent = sentEdits(GraphLoopTest::deadEnd, (body, ignoredSent) -> "".equals(body.get("step"))
                        ? Arrays.asList(edit("dead", body, "dead"), edit("good", body, "good"))
                        : Collections.singletonList(edit("deeper", body, "more")));
        assertThat(sent).containsExactly("first 400", "dead 400", "deeper 400", "good 201");
    }

    @Test
    @DisplayName("Where no edit gets further, it goes on from one that moved a problem to another field")
    void goesOnFromAnEditThatMovedAProblem() throws IOException {
        final List<Map<String, Object>> logged = new ArrayList<>();
        final Map<String, Object> start = new LinkedHashMap<>();
        start.put("firstDay", 1L);
        start.put("secondDay", 2L);
        GraphLoop.builder()
                .sending(GraphLoopTest::days)
                .near((body, ignoredSent) -> body.keySet()
                        .stream()
                        .map(k -> leftOut(body, k))
                        .collect(Collectors.toList()))
                .log(logged::add)
                .build()
                .run(start);
        assertThat(logged.stream().map(line -> line.get("edit") + " " + line.get("status")))
                .containsExactly("first 400", "leave out firstDay 400", "leave out secondDay 400",
                        "leave out secondDay 201");
    }

    private static GraphSent days(final Map<String, Object> body) {
        if (body.isEmpty()) {
            return new GraphSent("r", 201, "{}", null, 0);
        }
        final String errors = body.containsKey("firstDay") ? "{\"field\":\"firstDay\",\"m\":\"weekly\"}"
                : "{\"field\":\"firstDay\",\"m\":\"mandatory\"},"
                        + "{\"field\":\"secondDay\",\"m\":\"weekly\"}";
        return new GraphSent("r", 400, String.format(Locale.ROOT, "{\"errors\":[%s]}", errors),
                new Fault("", "Refused", "a.B.c:1"), 0);
    }

    private static Map.Entry<String, Map<String, Object>> leftOut(final Map<String, Object> body, final String field) {
        final Map<String, Object> edited = new LinkedHashMap<>(body);
        edited.remove(field);
        return new AbstractMap.SimpleEntry<>("leave out " + field, edited);
    }

    private static List<String> sentEdits(final GraphLoop.Sender sending, final GraphLoop.Edits near)
            throws IOException {
        final List<Map<String, Object>> logged = new ArrayList<>();
        GraphLoop.builder()
                .sending(sending)
                .near(near)
                .log(logged::add)
                .build()
                .run(Collections.singletonMap("step", ""));
        return logged.stream()
                .map(line -> line.get("edit") + " " + line.get("status"))
                .collect(Collectors.toList());
    }

    private static GraphSent deadEnd(final Map<String, Object> body) {
        final String step = String.valueOf(body.get("step"));
        return "good".equals(step) ? new GraphSent("r", 201, "{}", null, 0)
                : new GraphSent("r", 400, "", new Fault("", "Refused", "a.B.c:" + (step.isEmpty() ? 0 : 1)), 0);
    }

    private static GraphSent sent(final Map<String, Object> body) {
        final String step = String.valueOf(body.get("step"));
        final int passed = step.replace("stays", "").length();
        return passed >= 2 ? new GraphSent("r", 201, "{}", null, 0)
                : new GraphSent("r", 400, "", new Fault("", "Refused", "a.B.c:" + passed), 0);
    }

    private static Map.Entry<String, Map<String, Object>> edit(final String name, final Map<String, Object> body,
            final String added) {
        return new AbstractMap.SimpleEntry<>(name, Collections.singletonMap("step",
                String.valueOf(body.get("step")) + added));
    }
}
