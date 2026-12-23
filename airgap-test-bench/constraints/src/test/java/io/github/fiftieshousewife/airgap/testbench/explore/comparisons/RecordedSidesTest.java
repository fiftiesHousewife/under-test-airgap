package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Approvals;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.ReviewedEach;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class RecordedSidesTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(Approvals.class), "create",
            "(Ljava/lang/String;)V");
    private static final MethodRef SUBMIT = new MethodRef(Type.getInternalName(Approvals.class), "submit",
            "(Ljava/lang/String;)V");
    private static final MethodRef REVIEWED = new MethodRef(Type.getInternalName(Approvals.class), "reviewed",
            "(Ljava/lang/String;)V");
    private static final MethodRef KEEP = new MethodRef(Type.getInternalName(Approvals.class), "keep",
            "(Ljava/lang/String;)V");
    private static final String OPEN = Approvals.class.getName() + ".open:55#0";
    private static final String SWITCH = Approvals.class.getName() + ".create:21#0";
    private static final String DUPLICATE = Approvals.class.getName() + ".submit:33#0";

    private static Comparison at(final String place, final String result) {
        return new Comparison("branch", "getAsBoolean", Collections.singletonList(result), Collections.emptyList(),
                new Outcome(place.substring(0, place.indexOf('#')), "ne", result).withPlace(place));
    }

    private static Route toReturn(final MethodRef handler, final List<Comparison> recorded) {
        final Walker w = WalkFixtures.walker();
        final HandlerGraph g = GraphFixtures.graphRead(w, handler);
        return GraphFixtures.runOver(w, g)
                .judge((c, ignoredRounds) -> c)
                .sidesTaken(new RecordedSides(w, recorded))
                .build()
                .first(x -> x.getEnd().getKind() == NodeKind.RETURN && handler.equals(x.getMethod()))
                .orElseThrow(IllegalStateException::new);
    }

    private static Passed firstGate(final List<Comparison> recorded) {
        return toReturn(CREATE, recorded).getGates().get(0);
    }

    @Test
    @DisplayName("The first part of an && found false decides its gate alone, and the parts after it are not passed")
    void takesTheSideOfOnePartOfAnAnd() {
        final Route r = toReturn(SUBMIT, Collections.singletonList(new Comparison("branch", "getAsBoolean",
                Collections.singletonList("false"), Collections.emptyList(),
                new Outcome(DUPLICATE.substring(0, DUPLICATE.indexOf('#')), "eq", "true").withPlace(DUPLICATE))));
        assertThat(r.getGates()
                .stream()
                .filter(p -> p.getGate().getLine() == 33)
                .map(Passed::isDecided)).containsExactly(true);
    }

    @Test
    @DisplayName("A gate on the request's own text takes the side the request took there")
    void takesTheSideOfAGateOnTheRequest() {
        final String approved = Approvals.class.getName() + ".keep:40#0";
        assertThat(toReturn(KEEP, Collections.singletonList(at(approved, "true"))).getGates().get(0).isDecided())
                .isTrue();
    }

    @Test
    @DisplayName("A gate takes the side the request took there, and stays undecided where outcomes disagree")
    void takesTheSideTheRequestTook() {
        final String off = "false";
        assertAll(
                () -> assertThat(firstGate(Collections.singletonList(at(SWITCH, off))).isDecided()).isTrue(),
                () -> assertThat(firstGate(Collections.singletonList(at(SWITCH, off))).getTaken().getWhen()
                        .getOperator()).isEqualTo("=="),
                () -> assertThat(firstGate(Collections.singletonList(at(SWITCH, "true"))).getTaken().getWhen()
                        .getOperator()).isEqualTo("!="),
                () -> assertThat(firstGate(Arrays.asList(at(SWITCH, off), at(SWITCH, "true"))).isDecided())
                        .isFalse());
    }

    @Test
    @DisplayName("A gate in a helper called twice takes, in each call, the side the request took in that call")
    void takesTheSideOfEachCall() {
        final String reviewed = Approvals.class.getName() + ".reviewed(Ljava/lang/String;)V";
        final Route r = toReturn(REVIEWED, Arrays.asList(inCall(OPEN, "true", reviewed + "#0"),
                inCall(OPEN, "false", reviewed + "#2")));
        assertThat(r.getGates()
                .stream()
                .filter(p -> "open".equals(p.getMethod().getName()))
                .map(Passed::isDecided)).containsExactly(true, true);
    }

    @Test
    @DisplayName("A call's further node, as a call that may fail has, is numbered as the call's own instruction is")
    void numbersAFurtherNodeAsItsInstruction() {
        final MethodNode node = new MethodNode(Opcodes.ACC_STATIC, "twice", "()V", null, null);
        node.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "a/B", "one", "()V", false));
        node.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "a/B", "two", "()V", false));
        node.instructions.add(new InsnNode(Opcodes.RETURN));
        assertThat(RecordedSides.callsBefore(node, 5 * node.instructions.size() + 1)).isEqualTo(1L);
    }

    @Test
    @DisplayName("A gate in a method a lambda called takes the side kept with its call, or the lambda's caller's only")
    void takesTheSideKeptWithTheCallThatRanALambda() {
        final String owner = ReviewedEach.class.getName();
        final MethodRef reviewed = new MethodRef(Type.getInternalName(ReviewedEach.class), "reviewed",
                "(Ljava/lang/String;)V");
        final String ran = owner + ".each(Ljava/util/function/Consumer;Ljava/lang/String;)V#0";
        final String inLambda = owner + ".lambda$reviewed$0(Ljava/lang/String;)V#0";
        assertAll(
                () -> assertThat(openDecided(reviewed, inCall(owner + ".open:30#0", "true", ran)))
                        .containsExactly(true),
                () -> assertThat(openDecided(reviewed, inCall(owner + ".open:30#0", "true", inLambda)))
                        .containsExactly(true),
                () -> assertThat(openDecided(reviewed, inCall(owner + ".open:30#0", "true",
                        owner + ".reviewed(Ljava/lang/String;)V#0"))).containsExactly(false));
    }

    private static List<Boolean> openDecided(final MethodRef handler, final Comparison kept) {
        return toReturn(handler, Collections.singletonList(kept)).getGates()
                .stream()
                .filter(p -> "open".equals(p.getMethod().getName()))
                .map(Passed::isDecided)
                .collect(Collectors.toList());
    }

    private static Comparison inCall(final String place, final String result, final String site) {
        final Comparison c = at(place, result);
        return new Comparison(c.getKind(), c.getRead(), c.getValues(), c.getAmong(), c.getOutcome().withSite(site));
    }
}
