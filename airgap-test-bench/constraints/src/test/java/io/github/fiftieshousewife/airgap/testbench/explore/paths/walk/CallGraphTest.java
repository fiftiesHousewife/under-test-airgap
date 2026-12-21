package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Nested;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.CallGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class CallGraphTest {

    private static final String NESTED = Type.getInternalName(Nested.class);
    private static final String CHECK = "(Lcom/google/gson/JsonObject;)V";
    private static final MethodRef CREATE = new MethodRef(NESTED, "create", "(Ljava/lang/String;)Ljava/util/List;");
    private static final MethodRef NAMED = new MethodRef(NESTED, "named", CHECK);
    private static final MethodRef CHILD = new MethodRef(NESTED, "childOf", CHECK);

    @Test
    @DisplayName("A recursion is followed down from the root and cut where it comes back, whoever reached it")
    void cutsARecursionWhereItComesBack() {
        final CallGraph graph = CallGraph.of(WalkFixtures.walker().dispatch, CREATE, Limits.DEFAULTS.getCallDepth());
        assertThat(Arrays.asList(graph.isCut(CREATE, NAMED), graph.isCut(NAMED, CHILD), graph.isCut(CHILD, NAMED),
                graph.distance(CHILD)))
                .containsExactly(false, false, true, 2);
    }

    @Test
    @DisplayName("A call to a method further from the root than the most calls followed is cut")
    void cutsACallPastTheDeepest() {
        assertThat(CallGraph.of(WalkFixtures.walker().dispatch, CREATE, 1).isCut(NAMED, CHILD)).isTrue();
    }

    @Test
    @DisplayName("A check inside a recursion is read once, and path reading ends")
    void readsACheckInsideARecursion() {
        assertThat(WalkFixtures.paths(Nested.class, "create", "(Ljava/lang/String;)Ljava/util/List;"))
                .extracting(p -> p.getSite().getArguments().toString())
                .contains("[\"name.required\"]");
    }
}
