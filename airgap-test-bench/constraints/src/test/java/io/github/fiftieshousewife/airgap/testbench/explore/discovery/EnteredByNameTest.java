package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A method the agent kept is found by its class, name and descriptor; a name of another form finds none")
class EnteredByNameTest {

    private static final String VALIDATOR = "io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture"
            + ".ScheduledValidator";

    @Test
    @DisplayName("A kept name finds its method on the class path")
    void findsAMethodByItsKeptName() {
        assertThat(FixtureMethods.classes().entered(VALIDATOR + ".check(Ljava/util/Map;)I"))
                .hasValueSatisfying(found -> assertThat(found.getValue().name).isEqualTo("check"));
    }

    @Test
    @DisplayName("A name with no descriptor, no class, another descriptor or a class off the class path finds none")
    void findsNoneForANameNotOfTheKeptForm() {
        final ClassFiles classes = FixtureMethods.classes();
        assertAll(
                () -> assertThat(classes.entered(VALIDATOR + ".check")).isEmpty(),
                () -> assertThat(classes.entered("check(Ljava/util/Map;)I")).isEmpty(),
                () -> assertThat(classes.entered(".check()V")).isEmpty(),
                () -> assertThat(classes.entered(VALIDATOR + ".check()V")).isEmpty(),
                () -> assertThat(classes.entered("a.b.Missing.check()V")).isEmpty());
    }
}
