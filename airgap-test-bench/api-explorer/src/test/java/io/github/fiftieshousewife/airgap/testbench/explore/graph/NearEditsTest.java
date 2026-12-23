package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NearEditsTest {

    @Test
    @DisplayName("A gate reading a field the response names comes first, however far from the throw it was passed")
    void putsAGateOnAFieldTheResponseNamesFirst() {
        final Route r = Route.builder()
                .gates(Stream.of("itemCount", "a", "b", "c", "d").map(NearEditsTest::onField)
                        .collect(Collectors.toList()))
                .build();
        assertThat(NearEdits.nearest(r, "The parameter `itemCount` must be between 1 and 3.").get(0).get(0))
                .isEqualTo(onField("itemCount").getInHandler());
    }

    private static Passed onField(final String field) {
        return Passed.builder()
                .inHandler(new Condition("==", new BodyRead(new Const(field), null, "get"), new Const(1L)))
                .build();
    }

    @Test
    @DisplayName("A body's values are counted at every depth, so a value left out of a list's item counts")
    void countsTheValuesAtEveryDepth() {
        final Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", 1L);
        item.put("account", 2L);
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", 100L);
        body.put("lines", Collections.singletonList(item));
        assertThat(NearEdits.valuesIn(body)).isEqualTo(3);
    }

    @Test
    @DisplayName("An edit sending a field the document declares a list as a number breaks the body's shape")
    void findsAnEditThatBreaksADeclaredShape() {
        final NearEdits near = NearEdits.builder().shapes(Collections.singletonMap("rules", "array")).build();
        assertAll(
                () -> assertThat(near.keepsTheShapes(Collections.singletonMap("rules", 0L))).isFalse(),
                () -> assertThat(near.keepsTheShapes(Collections.singletonMap("rules", new ArrayList<>()))).isTrue(),
                () -> assertThat(near.keepsTheShapes(Collections.singletonMap("amount", 0L))).isTrue());
    }

    @Test
    @DisplayName("A route ends at the frame the agent kept a throw at when its class, method and line are the frame's")
    void endsAtTheFrameOfItsClassMethodAndLine() {
        assertThat(NearEdits.isThrowAt(route(NodeKind.THROW, 12), "a.b.Loans$Check.validate:12")).isTrue();
    }

    @Test
    @DisplayName("A route ending at a return on the frame's line doesn't end at the throw")
    void aReturnIsNoThrow() {
        assertThat(NearEdits.isThrowAt(route(NodeKind.RETURN, 12), "a.b.Loans$Check.validate:12")).isFalse();
    }

    @Test
    @DisplayName("A throw on another line of the method isn't the one the agent kept")
    void anotherLineIsAnotherThrow() {
        assertThat(NearEdits.isThrowAt(route(NodeKind.THROW, 13), "a.b.Loans$Check.validate:12")).isFalse();
    }

    private static Route route(final NodeKind kind, final int line) {
        return Route.builder()
                .gates(Collections.emptyList())
                .method(new MethodRef("a/b/Loans$Check", "validate", "()V"))
                .end(Node.builder().kind(kind).line(line).edges(Collections.emptyList()).build())
                .build();
    }
}
