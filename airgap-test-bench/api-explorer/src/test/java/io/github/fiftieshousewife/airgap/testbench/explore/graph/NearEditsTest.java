package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NearEditsTest {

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
