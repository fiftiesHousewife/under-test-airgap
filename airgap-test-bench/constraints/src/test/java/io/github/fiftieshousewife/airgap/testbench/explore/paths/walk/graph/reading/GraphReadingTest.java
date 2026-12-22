package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Recorded;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class GraphReadingTest {

    private static final String RECORDED = Type.getInternalName(Recorded.class);
    private static final String CREATE = "(Ljava/lang/String;ILjava/util/List;)V";

    @Test
    @DisplayName("A check that records its error is a gate whose two sides both go on to the method's return")
    void readsACheckThatRecordsItsError() {
        final MethodGraph g = graph("notNull", "(Ljava/lang/String;)L" + RECORDED + ";");
        final Node gate = g.of(NodeKind.GATE).get(0);
        final int ret = g.of(NodeKind.RETURN).get(0).getAt();
        assertAll(
                () -> assertThat(g.of(NodeKind.GATE)).hasSize(1),
                () -> assertThat(gate.getEdges()).extracting(e -> e.getWhen().toString())
                        .containsExactlyInAnyOrder("p0.held == null", "p0.held != null"),
                () -> assertThat(gate.getEdges()).allMatch(e -> e.getTo() == ret));
    }

    @Test
    @DisplayName("A switch is one gate with an edge for each case, its default throwing")
    void readsASwitchAsOneGate() {
        final MethodGraph g = graph("create", CREATE);
        final Node choice = g.of(NodeKind.GATE).get(0);
        final List<NodeKind> reached = choice.getEdges()
                .stream()
                .map(e -> g.at(e.getTo()).get().getKind())
                .collect(Collectors.toList());
        assertAll(
                () -> assertThat(choice.getEdges()).hasSize(3),
                () -> assertThat(reached).contains(NodeKind.THROW, NodeKind.CALL));
    }

    @Test
    @DisplayName("A call of the application's own method is a node holding the methods it may run and its arguments")
    void readsACallWithItsTargets() {
        assertThat(graph("create", CREATE).of(NodeKind.CALL)).anySatisfy(c -> assertAll(
                () -> assertThat(c.getTargets()).containsExactly(new MethodRef(RECORDED, "notNull",
                        "(Ljava/lang/String;)L" + RECORDED + ";")),
                () -> assertThat(c.getActuals().get(1)).hasToString("\"name\"")));
    }

    @Test
    @DisplayName("The test of the recorded errors at the end is a gate between a throw and the return")
    void readsTheFinalCheckOfTheRecordedErrors() {
        final MethodGraph g = graph("check", "()V");
        assertThat(g.of(NodeKind.GATE).get(0).getEdges()).extracting(e -> g.at(e.getTo()).get().getKind())
                .containsExactlyInAnyOrder(NodeKind.THROW, NodeKind.RETURN);
    }

    @Test
    @DisplayName("A branch the constants decide is no gate, and the side they rule out is reached by no edge")
    void followsABranchTheConstantsDecide() {
        final MethodGraph g = graph("fixed", "(Ljava/lang/String;)V");
        final int thrown = g.of(NodeKind.THROW).isEmpty() ? -1 : g.of(NodeKind.THROW).get(0).getAt();
        assertAll(
                () -> assertThat(g.of(NodeKind.GATE)).isEmpty(),
                () -> assertThat(g.getNodes()).flatExtracting(Node::getEdges).noneMatch(e -> e.getTo() == thrown));
    }

    @Test
    @DisplayName("A loop's gate has an edge back to the start of the loop")
    void readsALoopsEdgeBack() {
        final MethodGraph g = graph("each", "(Ljava/util/List;)V");
        assertThat(g.getNodes()).anySatisfy(n -> assertThat(n.getEdges()).anyMatch(e -> e.getTo() <= n.getAt()));
    }

    private static MethodGraph graph(final String name, final String desc) {
        return WalkFixtures.walker().summary(new MethodRef(RECORDED, name, desc), 0).getGraph();
    }
}
