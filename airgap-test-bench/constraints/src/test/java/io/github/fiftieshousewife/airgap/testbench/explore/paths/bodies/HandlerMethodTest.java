package io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.HandlerMethod;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Overloaded;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HandlerMethodTest {

    private static final ClassFiles CLASSES = Analysed.fixtureClasses();

    @Test
    @DisplayName("A handler named without a descriptor is the method of that name with most parameters")
    void findsTheOverloadWithMostParameters() {
        assertAll(
                () -> assertThat(HandlerMethod.of(CLASSES, Overloaded.class.getName() + ".create"))
                        .contains(new HandlerMethod(
                                "io/github/fiftieshousewife/airgap/testbench/explore/paths/fixture/calls/Overloaded",
                                "create",
                                "(Ljava/lang/String;Z)Ljava/lang/String;")),
                () -> assertThat(HandlerMethod.of(CLASSES, Overloaded.class.getName() + ".missing")).isEmpty(),
                () -> assertThat(HandlerMethod.of(CLASSES, "create")).isEmpty());
    }

    @Test
    @DisplayName("A handler named with a descriptor is that overload")
    void findsTheOverloadNamed() {
        final String one = "(Ljava/lang/String;)Ljava/lang/String;";
        assertThat(HandlerMethod.of(CLASSES, Overloaded.class.getName() + ".create" + one)
                .map(HandlerMethod::getDescriptor)).contains(one);
    }
}
