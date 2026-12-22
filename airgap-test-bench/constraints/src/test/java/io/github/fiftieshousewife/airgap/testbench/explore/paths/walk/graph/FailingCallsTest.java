package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Applying;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Parsing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Saves;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class FailingCallsTest {

    private static final MethodRef SAVES = new MethodRef(Type.getInternalName(Saves.class), "create",
            "(Ljava/lang/String;)Ljava/lang/Object;");
    private static final MethodRef PARSING = new MethodRef(Type.getInternalName(Parsing.class), "create",
            "(Ljava/lang/String;)V");
    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(Applying.class), "create",
            "(Ljava/lang/String;)V");
    private static final String NULL_POINTER = "java/lang/NullPointerException";

    @Test
    @DisplayName("A call on a member the body lacks throws a null pointer exception, a server error, past a gate on it")
    void throwsANullPointerExceptionWhereTheBodyLacksAMember() {
        final Walker w = WalkFixtures.walker();
        final HandlerGraph g = GraphFixtures.graphRead(w, CREATE);
        final Optional<Route> lacking = nullUse(w, g, c -> c);
        final Function<Condition, Object> everyMember = c -> c.toString().contains("body[")
                && c.getRight() != null && c.getRight().toString().equals("null")
                ? Boolean.valueOf("!=".equals(c.getOperator())) : c;
        assertAll(
                () -> assertThat(lacking.map(FailingCallsTest::lastGate)).hasValueSatisfying(
                        t -> assertThat(t).contains("body[", "== null")),
                () -> assertThat(lacking.map(r -> w.outcomes().statusOf(r.getEnd().thrownType()))).contains(500),
                () -> assertThat(nullUse(w, g, everyMember)).isEmpty());
    }

    @Test
    @DisplayName("A member read as a number fails with a number format exception where it isn't one, past a gate on it")
    void throwsANumberFormatExceptionWhereAMemberIsNoNumber() {
        assertThat(gateBefore(CREATE, "java/lang/NumberFormatException")).contains("not number", "body[");
    }

    @Test
    @DisplayName("A saved text longer than its column holds fails with a data integrity violation, past a gate on it")
    void throwsADataIntegrityViolationWhereATextIsTooLong() {
        assertThat(savedGate("length()", "> 100")).contains("body[name]", "length() > 100");
    }

    @Test
    @DisplayName("A helper parsing a member's text as a number fails with a number format exception where it is none")
    void throwsANumberFormatExceptionWhereAHelperParsesNoNumber() {
        assertThat(gateBefore(PARSING, "java/lang/NumberFormatException")).contains("not number", "body[count]");
    }

    @Test
    @DisplayName("A decimal format's parse of a member's text fails where it is no number, and its catch block throws")
    void throwsFromTheCatchBlockWhereADecimalFormatParsesNoNumber() {
        assertThat(gateBefore(PARSING, "java/lang/IllegalStateException")).contains("not number", "body[amount]");
    }

    @Test
    @DisplayName("A saved value its unique column may already hold fails with a data integrity violation, past a gate")
    void throwsADataIntegrityViolationWhereAUniqueValueIsTaken() {
        assertThat(savedGate("taken in", "(name)")).contains("body[name]", "taken in", "m_branch(name)");
    }

    private static String savedGate(final String kind, final String failing) {
        final Walker w = WalkFixtures.walker();
        final Function<Condition, Object> holds = c -> c.toString().contains(kind)
                ? Boolean.valueOf(c.toString().contains(failing))
                : c;
        return ending(GraphFixtures.run(w, GraphFixtures.graphRead(w, SAVES), holds),
                "org/springframework/dao/DataIntegrityViolationException")
                .map(FailingCallsTest::lastGate)
                .orElse("no route to a data integrity violation");
    }

    private static Optional<Route> nullUse(final Walker w, final HandlerGraph g,
            final Function<Condition, Object> holds) {
        return ending(GraphFixtures.run(w, g, holds), NULL_POINTER);
    }

    private static String gateBefore(final MethodRef handler, final String thrown) {
        final Walker w = WalkFixtures.walker();
        return ending(GraphFixtures.run(w, GraphFixtures.graphRead(w, handler), c -> c), thrown)
                .map(FailingCallsTest::lastGate)
                .orElse("no route to " + thrown);
    }

    private static String lastGate(final Route r) {
        return r.getGates()
                .get(r.getGates().size() - 1)
                .getInHandler()
                .toString();
    }

    private static Optional<Route> ending(final GraphRun run, final String thrown) {
        return run.first(r -> r.getEnd().getKind() == NodeKind.THROW && thrown.equals(r.getEnd().thrownType()));
    }
}
