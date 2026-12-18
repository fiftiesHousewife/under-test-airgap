package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class PathRulesTest {

    private static List<String> rulesOf(final String name) throws IOException, AnalyzerException {
        return rulesOf("TermValidator", name);
    }

    static List<String> heldEitherWay(final String validator, final String name)
            throws IOException, AnalyzerException {
        final MethodNode method = FixtureMethods.method(validator, name);
        final List<Integer> sites = new ErrorSites(Collections.emptySet()).in(method);
        final MethodPaths paths = new MethodPaths(FixtureMethods.FIXTURE + validator, method, sites);
        final PathRules rules = new PathRules(name);
        return PathRules.heldEitherWay(sites.stream()
                .flatMap(site -> paths.to(site).stream())
                .map(rules::of)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList())).stream()
                .map(PathRulesTest::shown)
                .collect(Collectors.toList());
    }

    static List<String> rulesOf(final String validator, final String name) throws IOException, AnalyzerException {
        final MethodNode method = FixtureMethods.method(validator, name);
        final String owner = FixtureMethods.FIXTURE + validator;
        final List<Integer> sites = new ErrorSites(Collections.emptySet()).in(method);
        final MethodPaths paths = new MethodPaths(owner, method, sites);
        final PathRules rules = new PathRules(name);
        return sites.stream()
                .flatMap(site -> paths.to(site).stream())
                .map(rules::of)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .map(PathRulesTest::shown)
                .collect(Collectors.toList());
    }

    private static String shown(final Rule rule) {
        final String when = rule.getOnlyWhen() == null ? "" : " when " + rule.getOnlyWhen().shown();
        return String.format(Locale.ROOT, "%s %s %s%s", rule.getFieldPath(), rule.getKeyword(), rule.getValues(), when);
    }

    @Test
    @DisplayName("A length below a bound gives a shortest length; a length at or past an exclusive bound gives no rule")
    void readsAShortestLengthAndNoExclusiveLength() throws IOException, AnalyzerException {
        assertThat(rulesOf("coded")).containsExactly("code minLength [3]");
    }

    @Test
    @DisplayName("A test that the body holds a field, failing, makes the field required; a length above a bound fails")
    void readsARequiredFieldAndALongestLength() throws IOException, AnalyzerException {
        assertThat(rulesOf("described")).containsExactly("locale required []", "name maxLength [100]");
    }

    @Test
    @DisplayName("A bound checked only when another field is sent a value holds only then")
    void readsABoundUnderAnotherFieldsValue() throws IOException, AnalyzerException {
        assertThat(rulesOf("byType")).containsExactly("minRate minimum [5] when rateType in [2]");
    }

    @Test
    @DisplayName("A field read from the body and found null makes it required")
    void readsANullCheck() throws IOException, AnalyzerException {
        assertThat(rulesOf("readFrom")).containsExactly("termFrequency required []");
    }

    @Test
    @DisplayName("A boolean read from the body that fails when false must be true")
    void readsABooleanThatMustBeTrue() throws IOException, AnalyzerException {
        assertThat(rulesOf("flagged")).containsExactly("active enum [true]");
    }

    @Test
    @DisplayName("A getter on the entry's own parameter, which the body was read into, reads a field of the body")
    void readsAGetterOnTheEntrysParameter() throws IOException, AnalyzerException {
        assertThat(rulesOf("requested")).containsExactly("term required []");
    }

    @Test
    @DisplayName("A field whose sending fails only while another is sent isn't taken beside it")
    void readsAFieldNotTakenBesideAnother() throws IOException, AnalyzerException {
        assertThat(rulesOf("exclusive")).containsExactly("clientId notTaken [] when groupId sent");
    }

    @Test
    @DisplayName("A field missing fails only while another is sent: it is required only beside that one")
    void readsAFieldRequiredBesideAnother() throws IOException, AnalyzerException {
        assertThat(rulesOf("passedWith")).containsExactly("locale required [] when repaymentEvery sent");
    }

    @Test
    @DisplayName("A field passed on the way to a failure of another check is no field the failure doesn't take")
    void readsNoFieldNotTakenPastAnotherCheck() throws IOException, AnalyzerException {
        assertThat(rulesOf("knownKey")).noneMatch(rule -> rule.contains("notTaken"));
    }

    @Test
    @DisplayName("A field sent beside another, failing under a switch, is no field the failure doesn't take")
    void readsNoFieldNotTakenUnderASwitch() throws IOException, AnalyzerException {
        assertThat(rulesOf("switched")).noneMatch(rule -> rule.contains("notTaken"));
    }

    @Test
    @DisplayName("A check failing on both its sides is still the failure's, not the guard before it")
    void readsNoFieldNotTakenPastACheckFailingBothWays() throws IOException, AnalyzerException {
        assertThat(rulesOf("eitherWay")).noneMatch(rule -> rule.contains("notTaken"));
    }

    @Test
    @DisplayName("A boolean read by a name holding has in another word is no test that a field is sent")
    void readsNoPresenceInAWordHoldingHas() throws IOException, AnalyzerException {
        assertThat(rulesOf("purchased")).noneMatch(rule -> rule.contains("notTaken"));
    }
}
