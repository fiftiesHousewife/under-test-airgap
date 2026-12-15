package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The names a value null at a frame's line was read by, each with the type the call made on it returns, from the
// fixture's code that reads a request's values by name
class NullKeysTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture"
            + ".reading.";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, String> keysAt(final String frame) throws URISyntaxException {
        final File classes = new File(NullKeysTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return new NullKeys(new ClassFiles(new ClassPathFiles(Collections.singletonList(classes))))
                .at(ThrownAt.of(FIXTURE + frame), null);
    }

    @Test
    void readsTheNameAValueStoredInALocalWasReadBy() throws URISyntaxException {
        assertThat(keysAt("Rescheduling.type:18")).containsExactly(entry("reschedulingType", "integer"));
    }

    @Test
    void readsTheNamesOfEachNestedObjectAValueWasReadFromAsAPath() throws URISyntaxException {
        assertThat(keysAt("Rescheduling.overridden:22")).containsEntry("allowAttributeOverrides.amortizationType",
                "boolean");
    }

    @Test
    void leavesOutTheNameOfAnObjectAValueAtTheSameLineWasReadFrom() throws URISyntaxException {
        assertThat(keysAt("Rescheduling.overridden:22")).doesNotContainKey("allowAttributeOverrides");
    }

    @Test
    void readsNoNameOnALineThatUsesNoValueReadByName() throws URISyntaxException {
        assertThat(keysAt("Command.parameterExists:16")).isEmpty();
    }

    @Test
    void readsNoNameAtAFrameWhoseClassIsNotOnTheClassPath() throws URISyntaxException {
        assertThat(keysAt("Missing.method:3")).isEmpty();
    }
}
