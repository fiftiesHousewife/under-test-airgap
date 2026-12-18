package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SummariesTest {

    private static final Pattern CONDITION = Pattern.compile(" when .*");

    private static List<String> rulesOf(final String type) throws IOException {
        return rulesOf(type, "validate").stream().map(rule -> CONDITION.matcher(rule).replaceFirst("")).distinct()
                .collect(Collectors.toList());
    }

    private static List<String> rulesOf(final String type, final String method) throws IOException {
        final Summaries summaries = new Summaries(new ClassFiles(FixtureMethods::classFile),
                new ErrorSites(Collections.singleton(FixtureMethods.FIXTURE + "TermError")));
        final PathRules rules = new PathRules(type);
        return summaries.of(FixtureMethods.FIXTURE + type, FixtureMethods.method(type, method)).getPaths()
                .stream().map(rules::of).filter(Optional::isPresent).map(Optional::get).map(SummariesTest::shown)
                .distinct().collect(Collectors.toList());
    }

    private static String shown(final Rule rule) {
        return String.format(Locale.ROOT, "%s %s %s%s", rule.getFieldPath(), rule.getKeyword(), rule.getValues(),
                rule.getOnlyWhen() == null ? "" : " when " + rule.getOnlyWhen().shown());
    }

    @Test
    @DisplayName("A builder's checks are read as rules on the fields each chain of calls was given")
    void liftsABuildersChecksToTheFieldsItWasGiven() throws IOException {
        assertThat(rulesOf("BuiltValidator")).containsExactlyInAnyOrder("loanType required []",
                "loanType minimum [1]", "loanType maximum [4]", "principal required []");
    }

    @Test
    @DisplayName("A check of the entry's own parameter, which no call passed a body field, is no rule on the body")
    void readsNoRuleFromAnEntrysParameter() throws IOException {
        assertThat(rulesOf("TermValidator")).isEmpty();
    }

    @Test
    @DisplayName("An equality checked in a called method is read on the two fields the call was given")
    void liftsAnEqualityInACalledMethod() throws IOException {
        assertThat(rulesOf("MatchedValidator")).contains("repeatPin sameAs [pin]");
    }

    @Test
    @DisplayName("An enum's own test of which constant it is, called on a field's constant, is a rule on the field")
    void liftsAnEnumsTestOfItsOwnConstant() throws IOException {
        assertThat(rulesOf("enums/FrequencyValidator"))
                .containsExactly("repaymentFrequencyType enum [DAYS, WEEKS, MONTHS]");
    }

    @Test
    @DisplayName("An enum's test it can't evaluate, or of a constant found from a code, parsed or read as a number, is"
            + " no rule")
    void readsNoRuleFromAnEnumTestItCannotEvaluate() throws IOException {
        assertThat(List.of(rulesOf("enums/DefaultedValidator"), rulesOf("enums/OverriddenValidator"),
                rulesOf("enums/CodedValidator"), rulesOf("enums/NumberedValidator")))
                .containsOnly(List.of());
    }

    @Test
    @DisplayName("An enum's own test is read where the field's text is changed before valueOf parses it")
    void liftsAnEnumsTestOfTextChangedFirst() throws IOException {
        assertThat(rulesOf("enums/UpperValidator")).containsExactly("frequency enum [DAYS]");
    }

    @Test
    @DisplayName("An enum's own test is read where the enum's factory takes the field's text as any character sequence")
    void liftsAnEnumsTestOfAFactoryTakingCharacters() throws IOException {
        assertThat(rulesOf("enums/SpelledValidator")).containsExactly("status enum [OPEN]");
    }

    @Test
    @DisplayName("A test of an enum got from the parsed enum is no test of the field")
    void readsNoTestOfAnEnumGotFromTheField() throws IOException {
        assertThat(rulesOf("enums/KindValidator", "derived")).isEmpty();
    }

    @Test
    @DisplayName("A field needed past an enum's own test, whose constants are read, is needed while the test is true")
    void readsAnEnumsTestAsTheCondition() throws IOException {
        assertThat(rulesOf("enums/KindValidator", "validate"))
                .containsExactly("groupId required [] when kind in [GROUP]");
    }

    @Test
    @DisplayName("A field not taken under a test of a row the application read, past a test of another field, may be")
    void readsNoRuleUnderATestOfARowRead() throws IOException {
        assertThat(rulesOf("paths/FloatingValidator", "validate")).noneMatch(rule -> rule.startsWith("rate"));
    }

    @Test
    @DisplayName("A field not taken past a test of the entry's own parameter, not of a row read, is still not taken")
    void readsAFieldNotTakenPastATestOfAParameter() throws IOException {
        assertThat(rulesOf("paths/FloatingValidator", "exclusive")).contains("b notTaken [] when a sent");
    }

    @Test
    @DisplayName("The test of a row a called method read is kept where the call shows no value for it, as unread")
    void readsNoRuleUnderATestOfARowReadInACalledMethod() throws IOException {
        assertThat(rulesOf("paths/FloatingService", "submit")).noneMatch(rule -> rule.startsWith("rate"));
    }
}
