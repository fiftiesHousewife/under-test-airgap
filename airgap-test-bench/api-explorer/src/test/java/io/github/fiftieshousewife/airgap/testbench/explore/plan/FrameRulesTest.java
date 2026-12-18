package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.BuiltValidator;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FrameRulesTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.";
    private static final String PAIRED = FIXTURE + "PairedValidator.validate(Ljava/util/Map;)V";
    private static final String[] VALIDATED = {"loan.loanType required []", "loan.loanType minimum [1]",
        "loan.loanType maximum [4]", "principal required []"};

    private static List<String> rulesAfter(final String frame, final List<String> entered)
            throws URISyntaxException {
        final FrameRules rules = new FrameRules(new ClassFiles(new ClassPathFiles(
                Collections.singletonList(fixtures()))), () -> entered);
        return rules.apply(new Fault("invalid", FIXTURE + "TermsInvalid", frame),
                new LinkedHashSet<>(Arrays.asList("loan.loanType", "principal", "note"))).stream()
                .map(FrameRulesTest::shown).collect(Collectors.toList());
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folder the fixture classes are in")
    private static File fixtures() throws URISyntaxException {
        return new File(BuiltValidator.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    private static List<String> pairedRules(final String... paths) throws URISyntaxException {
        final FrameRules rules = new FrameRules(new ClassFiles(new ClassPathFiles(Collections.singletonList(
                fixtures()))), () -> Collections.singletonList(PAIRED));
        return rules.apply(null, new LinkedHashSet<>(Arrays.asList(paths))).stream()
                .map(rule -> shown(rule) + " when " + rule.getOnlyWhen().shown())
                .collect(Collectors.toList());
    }

    private static String shown(final Rule rule) {
        return String.format(Locale.ROOT, "%s %s %s", rule.getFieldPath(), rule.getKeyword(), rule.getValues());
    }

    @Test
    @DisplayName("After a failure, the rules at its frame are read for the fields the create sends, by their last part")
    void readsTheRulesAtAFailuresFrame() throws URISyntaxException {
        assertThat(rulesAfter(FIXTURE + "BuiltValidator.validate:13", Collections.emptyList()))
                .containsExactlyInAnyOrder(VALIDATED);
    }

    @Test
    @DisplayName("After a failure with no exception, the methods the try entered that throw are read")
    void readsTheMethodsEnteredWithNoException() throws URISyntaxException {
        final FrameRules rules = new FrameRules(new ClassFiles(new ClassPathFiles(Collections.singletonList(
                fixtures()))), () -> Collections.singletonList(FIXTURE + "BuiltValidator.validate(Ljava/util/Map;)V"));
        assertThat(rules.apply(null, new LinkedHashSet<>(Arrays.asList("loan.loanType", "principal"))).stream()
                .map(FrameRulesTest::shown)).containsExactlyInAnyOrder(VALIDATED);
    }

    @Test
    @DisplayName("A method the failed try entered that holds an error site is read, though no frame is in it")
    void readsTheRulesInAMethodEntered() throws URISyntaxException {
        assertThat(rulesAfter("a.Elsewhere.handle:1",
                Collections.singletonList(FIXTURE + "BuiltValidator.validate(Ljava/util/Map;)V")))
                .containsExactlyInAnyOrder(VALIDATED);
    }

    @Test
    @DisplayName("Many failures of other exceptions before one leave its rules read as before")
    void readsTheSameRulesAfterManyOtherFailures() throws URISyntaxException {
        final FrameRules rules = new FrameRules(new ClassFiles(new ClassPathFiles(
                Collections.singletonList(fixtures()))), Collections::emptyList);
        final Set<String> paths = new LinkedHashSet<>(Arrays.asList("loan.loanType", "principal", "note"));
        for (int each = 0; each < 40; each++) {
            rules.apply(new Fault("invalid", "a.Other" + each, "a.Other.handle:1"), paths);
        }
        assertThat(rules.apply(new Fault("invalid", FIXTURE + "TermsInvalid", FIXTURE + "BuiltValidator.validate:13"),
                paths).stream().map(FrameRulesTest::shown)).containsExactlyInAnyOrder(VALIDATED);
    }

    @Test
    @DisplayName("A field failing beside another is not taken beside it; one needed beside another is required")
    void readsTheRulesBetweenTwoFields() throws URISyntaxException {
        assertThat(pairedRules("groupId", "clientId", "repaymentEvery", "locale"))
                .containsExactlyInAnyOrder("clientId notTaken [] when groupId sent",
                        "locale required [] when repaymentEvery sent");
    }

    @Test
    @DisplayName("A rule's condition names the other field by the whole path the create sends it at")
    void readsTheConditionOnTheOtherFieldsWholePath() throws URISyntaxException {
        assertThat(pairedRules("sms.groupId", "sms.clientId"))
                .containsExactly("sms.clientId notTaken [] when sms.groupId sent");
    }

    @Test
    @DisplayName("A field a method entered takes an enum's constant by place is one of its places; a row's isn't")
    void readsAClosedSetOfPlacesFromAMethodEntered() throws URISyntaxException {
        final FrameRules rules = new FrameRules(new ClassFiles(new ClassPathFiles(Collections.singletonList(
                fixtures()))), () -> Arrays.asList(FIXTURE + "PlacedTemplate.create(Ljava/util/Map;)Ljava/lang/String;",
                        FIXTURE + "PlacedTemplate.fromRow(Ljava/sql/ResultSet;)Ljava/lang/String;",
                        FIXTURE + "PlacedTemplate.fromSettings()Ljava/lang/String;",
                        FIXTURE + "PlacedTemplate.fromHelper(Ljava/sql/ResultSet;)Ljava/lang/String;"));
        assertThat(rules.apply(null, new LinkedHashSet<>(Arrays.asList("entity", "kind", "mode", "status")))
                .stream().map(FrameRulesTest::shown)).containsExactly("entity enum [0, 1]");
    }

    @Test
    @DisplayName("Each field a method entered looks a row up by refers to the row's table and key column")
    void readsTheTablesAnEnteredMethodLooksRowsUpIn() throws URISyntaxException {
        final FrameRules rules = new FrameRules(new ClassFiles(new ClassPathFiles(Collections.singletonList(
                fixtures()))), () -> Collections.singletonList(FIXTURE
                + "lookups.LoanAssembler.assemble(Ljava/util/Map;)J"));
        assertThat(rules.apply(null, new LinkedHashSet<>(Arrays.asList("productId", "clientId", "officeId"))).stream()
                .filter(rule -> "references".equals(rule.getKeyword()))
                .map(FrameRulesTest::shown))
                .containsExactlyInAnyOrder("productId references [m_product.id]",
                        "clientId references [m_client.client_id]");
    }
}
