package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mapped;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class RouteStatusTest {

    private static final String MAPPED = Type.getInternalName(Mapped.class);

    @Test
    @DisplayName("A run ending at a throw ends the request with the status its error mapper gives, else a server error")
    void endsWithTheMappersStatus() {
        final Walker w = WalkFixtures.walker();
        final HandlerGraph g = GraphFixtures.graphRead(w, new MethodRef(MAPPED, "check", "(I)V"));
        final GraphRun run = GraphRun.builder()
                .graph(g)
                .exits(Exits.of(g))
                .inCaller(new Translating(w))
                .holds(c -> c)
                .build();
        assertAll(
                () -> assertThat(statusAtThrowOf(run, w, "NotFound")).isEqualTo(404),
                () -> assertThat(statusAtThrowOf(run, w, "Broken")).isEqualTo(500),
                () -> assertThat(statusAtThrowOf(run, w, "IllegalStateException")).isEqualTo(500));
    }

    private static int statusAtThrowOf(final GraphRun run, final Walker w, final String type) {
        return run.first(r -> r.getEnd().getKind() == NodeKind.THROW && r.getEnd().thrownType().endsWith(type))
                .map(r -> w.statusOf(r.getEnd().thrownType()))
                .orElseThrow(AssertionError::new);
    }
}
