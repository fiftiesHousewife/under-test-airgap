package io.github.fiftieshousewife.airgap.maven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

// The airgap Maven plugin's local-start goal, run by each supported Maven: it finishes for an application that starts
// reaching nothing, drawing each start and how the loop ended in boxes as it goes, and stops for a person, naming the
// call, for one that reaches a system nobody has stood in for.
class LocalStartGoalTest {

    private static final String GOAL = "io.github.fiftieshousewife.airgap:airgap-maven-plugin:"
            + System.getProperty("airgap.it.version") + ":local-start";

    @ParameterizedTest
    @MethodSource("io.github.fiftieshousewife.airgap.maven.SampleBuilds#mavens")
    void finishesForAnApplicationThatReachesNothing(final String maven) throws IOException, InterruptedException {
        final SampleBuilds.Build build = SampleBuilds.build(maven, "local-start-ready", "compile", GOAL);

        assertAll(
                () -> assertThat(build.exit).as(build.output).isZero(),
                () -> assertThat(build.output).contains("airgap: +- start 1 ---", "airgap: | [ok] ready, 0 new refused",
                        "airgap: +- finished ---", "airgap: | finished: ready, and stayed so, with nothing refused"));
    }

    @ParameterizedTest
    @MethodSource("io.github.fiftieshousewife.airgap.maven.SampleBuilds#mavens")
    void stopsForAPersonNamingTheCall(final String maven) throws IOException, InterruptedException {
        final SampleBuilds.Build build = SampleBuilds.build(maven, "local-start-stops", "compile", GOAL);

        assertAll(
                () -> assertThat(build.exit).as(build.output).isNotZero(),
                () -> assertThat(build.output).contains("host-lookup billing.example.invalid",
                        "example.Demo.main(Demo.java:13)", "no system in the list has this address"));
    }
}
