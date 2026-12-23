package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NearEditsTest {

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
    @DisplayName("An edit making a field the document declares a list a number breaks its shape; keeping it doesn't")
    void findsAnEditThatBreaksADeclaredShape() {
        final NearEdits near = NearEdits.builder().shapes(Collections.singletonMap("rules", "array")).build();
        final Map<String, Object> body = Collections.singletonMap("rules", "a list of rules");
        assertAll(
                () -> assertThat(near.keepsTheShapes(body, Collections.singletonMap("rules", 0L))).isFalse(),
                () -> assertThat(near.keepsTheShapes(body, Collections.singletonMap("rules", new ArrayList<>())))
                        .isTrue(),
                () -> assertThat(near.keepsTheShapes(body, Collections.singletonMap("amount", 0L))).isTrue(),
                () -> assertThat(near.keepsTheShapes(body, body)).isTrue());
    }

    @Test
    @DisplayName("A route ends at the frame the agent kept a throw at when its class, method and line are the frame's")
    void endsAtTheFrameOfItsClassMethodAndLine() {
        assertThat(ThrowRoutes.isThrowAt(route(NodeKind.THROW, 12), "a.b.Loans$Check.validate:12")).isTrue();
    }

    @Test
    @DisplayName("A throw may be thrown from any of its innermost four frames, as one a factory made for a lambda is")
    void aThrowIsFromOneOfItsInnermostFrames() {
        assertThat(ThrowRoutes.thrownFrom(Arrays.asList("a.b.E.notFound:3", "a.b.Loans.lambda$fund$0:9",
                "a.b.Loans.fund:9", "a.b.Loans.create:30", "f.P.proceed:1"))).hasSize(4);
    }

    @Test
    @DisplayName("A route ending at a return on the frame's line doesn't end at the throw")
    void aReturnIsNoThrow() {
        assertThat(ThrowRoutes.isThrowAt(route(NodeKind.RETURN, 12), "a.b.Loans$Check.validate:12")).isFalse();
    }

    @Test
    @DisplayName("A throw on another line of the method isn't the one the agent kept")
    void anotherLineIsAnotherThrow() {
        assertThat(ThrowRoutes.isThrowAt(route(NodeKind.THROW, 13), "a.b.Loans$Check.validate:12")).isFalse();
    }

    private static Route route(final NodeKind kind, final int line) {
        return Route.builder()
                .gates(Collections.emptyList())
                .method(new MethodRef("a/b/Loans$Check", "validate", "()V"))
                .end(Node.builder().kind(kind).line(line).edges(Collections.emptyList()).build())
                .build();
    }
}
