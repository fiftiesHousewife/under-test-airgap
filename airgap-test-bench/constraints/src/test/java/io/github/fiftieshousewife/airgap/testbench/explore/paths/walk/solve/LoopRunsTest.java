package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Assigned;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Exits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Iterated;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Passes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Judging.State;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class LoopRunsTest {

    static Stream<Arguments> cases() {
        return Stream.of(
                Arguments.of("message", "{\"text\":\"false\"}"),
                Arguments.of("message", "{\"text\":\"no\"}"),
                Arguments.of("last", "{\"text\":\"a\"}"),
                Arguments.of("checked", "{\"text\":\",main\"}"),
                Arguments.of("checked", "{\"text\":\"x,main\"}"),
                Arguments.of("grouped", "{\"text\":\";main\"}"),
                Arguments.of("grouped", "{\"text\":\"x;main\"}"),
                Arguments.of("numbered", "{\"text\":\"x,7\"}"),
                Arguments.of("numbered", "{\"text\":\"1,7\"}"),
                Arguments.of("sequential", "{\"text\":\"a\"}"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("cases")
    void decidesWhereTheHandlerEnds(final String name, final String body) {
        final Passes handler = new Passes();
        final String real = GraphEnds.realEnd(new Asked(handler, name, body));
        assertThat(GraphEnds.decidedEnds(new Asked(handler, name, body), true))
                .containsExactly(real);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("cases")
    void leavesNoGateUndecided(final String name, final String body) {
        assertThat(GraphEnds.undecidedGates(new Asked(new Passes(), name, body))).isEmpty();
    }

    @Test
    void leavesAValueUndecidedWhereALaterBranchMaySetIt() {
        assertThat(GraphEnds.decidedEnds(new Asked(new Passes(), "sequential", "{\"text\":\"a\"}"), false)).isEmpty();
    }

    static Stream<Arguments> iterated() {
        return Stream.of(
                Arguments.of(new Iterated(), "skipped", "{\"text\":\"head,x\"}"),
                Arguments.of(new Iterated(), "skipped", "{\"text\":\"x,head\"}"),
                Arguments.of(new Iterated(), "paired", "{\"text\":\"name,value\"}"),
                Arguments.of(new Iterated(), "paired", "{\"text\":\"value,x\"}"),
                Arguments.of(new Iterated(), "removed", "{\"text\":\"head,x\"}"),
                Arguments.of(new Iterated(), "removed", "{\"text\":\"x,head\"}"),
                Arguments.of(new Iterated(), "any", "{\"text\":\",\"}"),
                Arguments.of(new Iterated(), "any", "{\"text\":\"a\"}"),
                Arguments.of(new Iterated(), "zipped", "{\"text\":\"x,x,x,y\"}"),
                Arguments.of(new Iterated(), "zipped", "{\"text\":\"x,y\"}"),
                Arguments.of(new Iterated(), "zipped", "{\"text\":\"x\"}"));
    }

    static Stream<Arguments> assigned() {
        return Stream.of(
                Arguments.of(new Assigned(), "carried", "{\"text\":\"b,a\"}"),
                Arguments.of(new Assigned(), "carried", "{\"text\":\"a,b\"}"),
                Arguments.of(new Assigned(), "twice", "{\"text\":\"b,a\"}"),
                Arguments.of(new Assigned(), "twice", "{\"text\":\"a,x\"}"),
                Arguments.of(new Assigned(), "twice", "{\"text\":\"x,b\"}"),
                Arguments.of(new Assigned(), "same", "{\"text\":\"a,b\"}"),
                Arguments.of(new Assigned(), "same", "{\"text\":\"a,x\"}"),
                Arguments.of(new Assigned(), "after", "{\"text\":\"a,b\"}"),
                Arguments.of(new Assigned(), "innerThenOuter", "{\"text\":\"a,b\"}"),
                Arguments.of(new Assigned(), "readInSecond", "{\"text\":\"a,b\"}"),
                Arguments.of(new Assigned(), "flagged", "{\"text\":\"a,b\"}"));
    }

    static Stream<Arguments> exits() {
        return Stream.of(
                Arguments.of(new Exits(), "caught", "{\"text\":\"bad,7\"}"),
                Arguments.of(new Exits(), "caught", "{\"text\":\"bad,x\"}"),
                Arguments.of(new Exits(), "caughtLast", "{\"text\":\"bad,x\"}"),
                Arguments.of(new Exits(), "caughtLast", "{\"text\":\"x,bad\"}"),
                Arguments.of(new Exits(), "labelled", "{\"text\":\"x;stop,a\"}"),
                Arguments.of(new Exits(), "labelled", "{\"text\":\"a;stop\"}"),
                Arguments.of(new Exits(), "labelled", "{\"text\":\"stop;a\"}"),
                Arguments.of(new Exits(), "broken", "{\"text\":\"a,stop,x\"}"),
                Arguments.of(new Exits(), "broken", "{\"text\":\"x,stop,a\"}"));
    }

    @ParameterizedTest(name = "{1} {2}")
    @MethodSource({"iterated", "assigned", "exits"})
    void decidesNoEndTheHandlerDoesNotReach(final Object handler, final String name, final String body) {
        final String real = GraphEnds.realEnd(new Asked(handler, name, body));
        assertThat(GraphEnds.decidedEnds(new Asked(handler, name, body), true)).allMatch(real::equals);
    }

    static Stream<Arguments> throwsJudged() {
        return Stream.of(
                Arguments.of("message", "{\"text\":\"false\"}", "flag.not.boolean"),
                Arguments.of("last", "{\"text\":\"a\"}", "ended.on.a"),
                Arguments.of("checked", "{\"text\":\",main\"}", "code.main"),
                Arguments.of("grouped", "{\"text\":\";main\"}", "code.found"),
                Arguments.of("numbered", "{\"text\":\"x,7\"}", "code.seven"));
    }

    @ParameterizedTest(name = "{0} {1} {2}")
    @MethodSource("throwsJudged")
    void judgesNoPathTakenThatTheHandlerDoesNotTake(final String name, final String body, final String message) {
        assertThat(GraphEnds.pathStates(new Asked(new Passes(), name, body), message)).doesNotContain(State.FIRES);
    }
}
