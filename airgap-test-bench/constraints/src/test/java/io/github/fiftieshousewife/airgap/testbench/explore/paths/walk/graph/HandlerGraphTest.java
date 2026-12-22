package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Commands;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Products;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Limits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class HandlerGraphTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(Handler.class), "create", "(II)V");
    private static final MethodRef AMOUNT = new MethodRef(Type.getInternalName(Handler.Validator.class), "amount",
            "(I)V");
    private static final String COMMANDS = Type.getInternalName(Commands.class);
    private static final MethodRef PRODUCTS = new MethodRef(Type.getInternalName(Products.class), "create",
            "(Ljava/lang/String;)V");
    private static final MethodRef WITH_RETRY = new MethodRef(COMMANDS, "withRetry",
            "(L" + COMMANDS + "$Context;)V");
    private static final FieldRead HELD = new FieldRead("commandHeld", new Param(1));

    @Test
    @DisplayName("A handler's graph holds each method its calls reach, with the call that reaches it")
    void holdsEachMethodReachedWithItsCall() {
        final HandlerGraph g = graph();
        final List<CallStep> chain = g.chainTo(AMOUNT);
        assertAll(
                () -> assertThat(g.methods()).containsExactly(CREATE, AMOUNT),
                () -> assertThat(chain).singleElement().extracting(CallStep::getCaller).isEqualTo(CREATE));
    }

    @Test
    @DisplayName("A called method's gate reads in the handler's terms with the call's arguments in place")
    void readsACalledGateInTheHandlersTerms() {
        final HandlerGraph g = graph();
        final Condition own = g.graph(AMOUNT).of(NodeKind.GATE).get(0).getEdges().get(0).getWhen();
        final CallStep step = g.chainTo(AMOUNT).get(0);
        final Condition inHandler = new Translating(WalkFixtures.walker(), CREATE)
                .inCaller(step.getCaller(), step.getCall().getActuals(), own);
        assertAll(
                () -> assertThat(own.toString()).contains("p0").contains("1000"),
                () -> assertThat(inHandler.toString()).contains("p1").contains("1000").doesNotContain("p0"));
    }

    @Test
    @DisplayName("Each side of a gate reaches the ways out after it, a call's exceptions among them")
    void readsTheWaysOutEachSideReaches() {
        final HandlerGraph g = graph();
        final Exits exits = Exits.of(g, WalkFixtures.walker().outcomes()::catches);
        final Node own = g.graph(AMOUNT).of(NodeKind.GATE).get(0);
        final Node term = g.graph(CREATE).of(NodeKind.GATE).get(0);
        assertAll(
                () -> assertThat(own.getEdges()).filteredOn(e -> exits.onlyThrows(AMOUNT, e)).hasSize(1),
                () -> assertThat(exits.ofMethod(CREATE)).containsExactlyInAnyOrder(Exits.RETURNS,
                        "java/lang/IllegalArgumentException"),
                () -> assertThat(term.getEdges()).noneMatch(e -> exits.onlyThrows(CREATE, e)));
    }

    @Test
    @DisplayName("A field of an object made in the caller reads in the caller's terms as what its constructor stored")
    void readsAFieldOfAnObjectMadeInTheCallerAsStored() {
        final HandlerGraph g = GraphFixtures.graphRead(WalkFixtures.walker(), PRODUCTS);
        final CallStep step = g.chainTo(WITH_RETRY).get(1);
        final Term inCaller = new Translating(WalkFixtures.limited(Limits.DEFAULTS), PRODUCTS)
                .termInCaller(step.getCaller(), step.getCall().getActuals(), HELD);
        assertThat(inCaller.toString()).doesNotContain("Context.<init>").contains("Command.from");
    }

    private static HandlerGraph graph() {
        return GraphFixtures.graphRead(WalkFixtures.walker(), CREATE);
    }
}
