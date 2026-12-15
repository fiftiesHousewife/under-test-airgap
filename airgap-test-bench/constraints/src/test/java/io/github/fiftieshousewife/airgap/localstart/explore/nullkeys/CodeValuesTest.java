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
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The values the code nearest a failure turns a named value into an enum by: of two enums read by one name, the one
// read beside the failing class; and the texts the method thrown in compares a named value with
class CodeValuesTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.";
    private static final String RULE = "paymentAllocationRule";

    private static Map<String, List<String>> near(final String frame) throws URISyntaxException {
        return near(frame, RULE);
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, List<String>> near(final String frame, final String name) throws URISyntaxException {
        final File classes = new File(CodeValuesTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return new CodeValues(new ClassPathFiles(Collections.singletonList(classes)))
                .near(ThrownAt.of(FIXTURE + frame), Collections.emptyList(), Collections.singleton(name));
    }

    @Test
    void readsTheConstantsOfTheEnumTheNearestCodeTurnsANamedValueInto() throws URISyntaxException {
        assertAll(
                () -> assertThat(near("allocation.AllocationValidator.fail:11"))
                        .containsEntry(RULE, Arrays.asList("DUE_FEE", "DUE_PENALTY")),
                () -> assertThat(near("other.OtherParser.rule:13"))
                        .containsEntry(RULE, Arrays.asList("PENALTY", "FEE")));
    }

    // Only the method thrown in is read for comparisons: period, compared in the same class, isn't named here
    @Test
    void readsTheTextsTheMethodThrownInComparesANamedValueWith() throws URISyntaxException {
        assertAll(
                () -> assertThat(near("comparing.Comparing.status:27", "command"))
                        .containsEntry("command", Arrays.asList("start", "stop")),
                () -> assertThat(near("comparing.Comparing.status:27", "period")).isEmpty());
    }

    // The caller reads the value it passes through a getter of a request's body bound to an object
    @Test
    void namesALookedUpValueByTheGetterItsCallerReadItBy() throws URISyntaxException {
        final String deliveries = "io.github.fiftieshousewife.airgap.localstart.explore.referencedata.Deliveries.";
        assertThat(thrownIn(Arrays.asList(deliveries + "lambda$byId$1:16", deliveries + "byId:15",
                deliveries + "placed:12"), "deliveryMethod")).containsEntry("deliveryMethod",
                        Arrays.asList("1", "4", "300"));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, List<String>> thrownIn(final List<String> frames, final String name)
            throws URISyntaxException {
        final File classes = new File(CodeValuesTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        final List<ThrownAt> thrown = frames.stream().map(ThrownAt::of).collect(Collectors.toList());
        return new CodeValues(new ClassPathFiles(Collections.singletonList(classes))).near(thrown.get(0),
                thrown.subList(1, thrown.size()), Collections.singleton(name));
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
