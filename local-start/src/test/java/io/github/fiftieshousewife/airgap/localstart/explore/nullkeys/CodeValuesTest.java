package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The values the code nearest a failure turns a named value into an enum by: of two enums read by one name, the one
// read beside the failing class
class CodeValuesTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.";
    private static final String RULE = "paymentAllocationRule";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, List<String>> near(final String frame) throws URISyntaxException {
        final File classes = new File(CodeValuesTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return new CodeValues(new ClassPathFiles(Collections.singletonList(classes)))
                .near(ThrownAt.of(FIXTURE + frame), Collections.singleton(RULE));
    }

    @Test
    void readsTheConstantsOfTheEnumTheNearestCodeTurnsANamedValueInto() throws URISyntaxException {
        assertAll(
                () -> assertThat(near("allocation.AllocationValidator.fail:11"))
                        .containsEntry(RULE, Arrays.asList("DUE_FEE", "DUE_PENALTY")),
                () -> assertThat(near("other.OtherParser.rule:13"))
                        .containsEntry(RULE, Arrays.asList("PENALTY", "FEE")));
    }

    @Test
    void readsNothingFromPackagesMoreThanOneAboveTheFrames() throws URISyntaxException {
        assertThat(near("unrelated.far.Far.fail:10")).isEmpty();
    }

    @Test
    void readsTheFramesPackageThenTheOneAboveEachOfThreePartsOrMore() {
        assertAll(
                () -> assertThat(CodeValues.places("org.example.loans.domain.Loan"))
                        .containsExactly("org.example.loans.domain", "org.example.loans"),
                () -> assertThat(CodeValues.places("org.example.loans.Loan")).containsExactly("org.example.loans"),
                () -> assertThat(CodeValues.places("org.example.Loan")).isEmpty());
    }
}
