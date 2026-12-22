package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Rescued;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class CatchBlocksTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(Rescued.class), "create",
            "(Ljava/lang/String;)V");

    @Test
    @DisplayName("A throw a caller's catch block catches goes on from the block, and isn't thrown out of the handler")
    void goesOnFromTheCatchBlockInTheCaller() {
        final Walker w = WalkFixtures.walker();
        final HandlerGraph g = GraphFixtures.graphRead(w, CREATE);
        final Exits exits = Exits.of(g, w.outcomes()::catches);
        final GraphRun run = GraphFixtures.run(w, g, c -> c);
        final Optional<Route> unreadable = run.first(r -> r.getDepth() == 0
                && String.valueOf(r.getEnd().getValue()).contains("body.unreadable"));
        assertAll(
                () -> assertThat(unreadable).hasValueSatisfying(r -> assertThat(r.getGates())
                        .anyMatch(p -> p.getInHandler().toString().contains("startsWith"))),
                () -> assertThat(exits.ofMethod(CREATE)).doesNotContain("java/lang/IllegalStateException")
                        .contains("java/lang/IllegalArgumentException", Exits.RETURNS));
    }
}
