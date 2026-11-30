package io.github.fiftieshousewife.airgap.agent.cucumber;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// Cucumber 4's scenario, a PickleEvent with public fields, is read as well as Cucumber 5 and later's Pickle; a
// scenario that can't be read is still a scenario.
class CucumberScenariosTest {

    // As Cucumber 4's PickleLocation.
    public static final class PickleLocation {
        // @return the line
        public int getLine() {
            return 7;
        }
    }

    // As Cucumber 4's PickleTag.
    public static final class PickleTag {
        // @return the tag
        public String getName() {
            return "@billing";
        }
    }

    // As Cucumber 4's Pickle.
    public static final class OldPickle {
        // @return the name
        public String getName() {
            return "Paying an invoice";
        }

        // @return where it is
        public List<PickleLocation> getLocations() {
            return Arrays.asList(new PickleLocation());
        }

        // @return its tags
        public List<PickleTag> getTags() {
            return Arrays.asList(new PickleTag());
        }
    }

    // As Cucumber 4's PickleEvent.
    @SuppressFBWarnings(value = "URF_UNREAD_PUBLIC_OR_PROTECTED_FIELD",
            justification = "Read by reflection, as Cucumber 4's are")
    public static final class PickleEvent {
        public final String uri = "file:" + System.getProperty("user.dir") + File.separator + "features/pay.feature";
        public final OldPickle pickle = new OldPickle();
    }

    @Test
    void readsCucumberFoursScenario() {
        final PickleEvent scenario = new PickleEvent();

        assertAll(
                () -> assertThat(CucumberScenarios.name(scenario))
                        .isEqualTo("features/pay.feature:7 Paying an invoice"),
                () -> assertThat(CucumberScenarios.tags(scenario)).containsExactly("billing"));
    }

    @Test
    void namesAScenarioItCantReadAsOne() {
        assertAll(
                () -> assertThat(CucumberScenarios.name("not a scenario")).isEqualTo("(a Cucumber scenario)"),
                () -> assertThat(CucumberScenarios.tags("not a scenario")).isEmpty(),
                () -> assertThat(CucumberScenarios.file("/elsewhere/x.feature")).isEqualTo("/elsewhere/x.feature"),
                () -> assertThat(CucumberScenarios.file("file:src/test/resources/features/getcustomer.feature"))
                        .as("as Cucumber 4 writes it").isEqualTo("src/test/resources/features/getcustomer.feature"));
    }
}
