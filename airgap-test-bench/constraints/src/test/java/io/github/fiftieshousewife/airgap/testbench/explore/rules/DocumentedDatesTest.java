package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Verdict;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A date the document shows written with a pattern and a locale other fields hold is read with them")
class DocumentedDatesTest {

    private static final Map<String, String> EXAMPLES = Map.of("activationDate", "17 December 2026",
            "dateFormat", "dd MMMM yyyy", "locale", "en", "name", "Smith");

    private static CreateRequestRules model() {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(DocumentedDates.of(EXAMPLES, Rule.builder().fieldPath("").keyword("").source(RuleSource.API_DOCUMENT)
                .readAt("POST /groups").build()));
        return model;
    }

    private static Verdict meets(final String date, final String locale) {
        final Map<String, String> body = Map.of("activationDate", date, "dateFormat", "dd MMMM yyyy", "locale", locale);
        return model().effectiveRule(FieldPath.of("activationDate"), RuleKind.PARSED_WITH,
                RequestValues.of(body))
                        .map(rule -> MeetsAll.verdict(rule, RequestValues.of(body))).orElse(Verdict.UNKNOWN);
    }

    @Test
    @DisplayName("The date parses only with the pattern in the locale's language")
    void judgesTheDateByThePatternAndTheLocale() {
        assertAll(
                () -> assertThat(meets("24 December 2026", "en")).isEqualTo(Verdict.MEETS),
                () -> assertThat(meets("24 December 2026", "fr")).isEqualTo(Verdict.BREAKS),
                () -> assertThat(meets("agacsw", "en")).isEqualTo(Verdict.BREAKS));
    }

    @Test
    @DisplayName("The pattern and the locale are needed while the date is sent, and only then")
    void needsThePatternAndTheLocaleBesideTheDate() {
        final Map<String, String> withDate = Map.of("activationDate", "17 December 2026");
        assertAll(
                () -> assertThat(model().effectiveRule(FieldPath.of("dateFormat"), RuleKind.REQUIRED,
                        RequestValues.of(withDate)))
                        .isPresent(),
                () -> assertThat(model().effectiveRule(FieldPath.of("locale"), RuleKind.REQUIRED,
                        RequestValues.of(withDate)))
                        .isPresent(),
                () -> assertThat(model().effectiveRule(FieldPath.of("locale"), RuleKind.REQUIRED,
                        RequestValues.of(Map.of("name",
                        "Smith")))).isEmpty());
    }

    @Test
    @DisplayName("Without a pattern among the examples no field is tied to another")
    void readsNothingWithoutAPattern() {
        assertThat(DocumentedDates.of(Map.of("activationDate", "17 December 2026", "locale", "en"),
                Rule.builder().fieldPath("").keyword("").source(RuleSource.API_DOCUMENT).readAt("a").build()))
                .isEqualTo(List.of());
    }

    @Test
    @DisplayName("The date's example is a value to try, so a date that doesn't parse is offered one that does")
    void offersTheDocumentedDate() {
        assertThat(model().candidates(FieldPath.of("activationDate"), RequestValues.of(Map.of("activationDate",
                "agacsw"))))
                .containsExactly("17 December 2026");
    }

    @Test
    @DisplayName("A short example that is no language, or under which no date parses, is no locale")
    void readsTheLocaleUnderWhichTheDateParses() {
        final Map<String, String> examples = new LinkedHashMap<>();
        examples.put("type", "fee");
        examples.put("answer", "no");
        examples.put("odd", "dd MMMM yyyy QQQQQQ");
        examples.put("dateFormat", "dd MMMM yyyy");
        examples.put("locale", "en");
        examples.put("submittedOnDate", "17 December 2026");
        assertThat(DocumentedDates.of(examples, Rule.builder().fieldPath("").keyword("").source(RuleSource.API_DOCUMENT)
                .readAt("POST /charges").build()).get(0).getValues()).containsExactly("dateFormat", "locale");
    }

    @Test
    @DisplayName("A date is read only with a pattern and a locale in its own object or one around it")
    void pairsADateOnlyWithFieldsAroundIt() {
        final Map<String, String> examples = new LinkedHashMap<>();
        examples.put("clientArray.dateFormat", "dd MMMM yyyy");
        examples.put("clientArray.locale", "en");
        examples.put("clientArray.submittedOnDate", "17 December 2026");
        examples.put("savingsArray.transactionDate", "17 December 2026");
        examples.put("dateFormat", "dd MMMM yyyy");
        examples.put("locale", "en");
        examples.put("closeDate", "17 December 2026");
        assertThat(DocumentedDates.of(examples, Rule.builder().fieldPath("").keyword("").source(RuleSource.API_DOCUMENT)
                .readAt("POST /accounts").build()).stream()
                .filter(rule -> "parsedWith".equals(rule.getKeyword()))
                .map(rule -> rule.getFieldPath() + " " + rule.getValues()))
                .containsExactly("clientArray.submittedOnDate [clientArray.dateFormat, clientArray.locale]",
                        "savingsArray.transactionDate [dateFormat, locale]", "closeDate [dateFormat, locale]");
    }
}
