package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.NotTaken;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("What a try showed reaches the next try through the create's model")
class TriedRulesTest {

    @Test
    void givesTheFieldSentARejectedValueWhatTheCheckOnItsColumnAllows() {
        final CreateTries tries = tries(fields(field("kind", "string", "PERSONAL"), field("term", "integer", "40")));
        final TryOutcome read = TryOutcome.builder().status(400).text("{}").columnConstraints(Map.of(
                "PERSONAL", new Declared(false, Map.of(), List.of("BUSINESS", "FARM")),
                "40", new Declared(false, Map.of("minimum", "1", "maximum", "12"), List.of())).entrySet()).build();

        final CreateRequestRules model = new CreateRequestRules();
        final TryOutcome next = new TriedRules(model, "POST /loans", (ignored, ignoredPaths) -> List.of())
                .added(read, Map.of(), tries);

        assertAll(
                () -> assertThat(model.candidates(FieldPath.of("kind"), RequestValues.none()))
                        .containsExactly("BUSINESS", "FARM"),
                () -> assertThat(Rule.limitsOf(model.effectiveRules(FieldPath.of("term"), RequestValues.none())))
                        .containsOnly(Map.entry("minimum", "1"), Map.entry("maximum", "12")),
                () -> assertThat(next.getColumnConstraints()).isEmpty());
    }

    @Test
    void tiesWhatTheSchemaHoldsToNoFieldWhenSeveralSentTheValueBound() {
        final CreateTries tries = tries(fields(field("term", "integer", "40"), field("grace", "integer", "40")));
        final TryOutcome read = TryOutcome.builder().status(400).text("{}").columnConstraints(Map.of(
                "40", new Declared(false, Map.of("maximum", "12"), List.of())).entrySet()).build();

        final CreateRequestRules model = new CreateRequestRules();
        new TriedRules(model, "POST /loans", (ignored, ignoredPaths) -> List.of()).added(read, Map.of(), tries);

        assertThat(Stream.of("term", "grace").map(FieldPath::of).map(path -> model.effectiveRules(path,
                RequestValues.none()))).allMatch(List::isEmpty);
    }

    @Test
    void tiesWhatTheSchemaHoldsToNoFieldSentTrue() {
        final CreateTries tries = tries(fields(field("manualEntriesAllowed", "boolean", "true")));
        final TryOutcome read = TryOutcome.builder().status(404).text("{}").columnConstraints(Map.of(
                "true", new Declared(false, Map.of("maxLength", "1"), List.of())).entrySet()).build();

        final CreateRequestRules model = new CreateRequestRules();
        new TriedRules(model, "POST /glaccounts", (ignored, ignoredPaths) -> List.of()).added(read, Map.of(), tries);

        assertThat(model.effectiveRules(FieldPath.of("manualEntriesAllowed"), RequestValues.none())).isEmpty();
    }

    @Test
    @DisplayName("A field a source showed required stays required in later tries")
    void holdsAFieldRequiredFromTheTryItsSourceShowedItInOn() {
        final CreateTries tries = tries(fields(field("name", "string", "a3k9")));
        final CreateRequestRules model = new CreateRequestRules();
        new TriedRules(model, "POST /loans", (ignored, ignoredPaths) -> List.of())
                .requiredBy(Set.of("officeId"), RuleSource.BYTECODE)
                .added(TryOutcome.builder().status(400).text("{}").missing(Map.of("officeId", "integer")).build(),
                        Map.of(), tries);

        assertThat(new TriedRules(model, "POST /loans", (ignored, ignoredPaths) -> List.of())
                .added(TryOutcome.builder().status(400).text("{}").missing(Map.of("officeId", "integer")).build(),
                        Map.of(), tries)
                .getRequired()).containsExactly("officeId");
    }

    @Test
    @DisplayName("A field the application said it doesn't take is held so, and is required no more")
    void holdsAFieldNotTakenAndNoLongerRequired() {
        final CreateTries tries = tries(fields(field("name", "string", "a3k9")));
        final CreateRequestRules model = new CreateRequestRules();
        final TriedRules rules = new TriedRules(model, "POST /loans", (ignored, ignoredPaths) -> List.of())
                .requiredBy(Set.of("officeId"), RuleSource.MESSAGE);
        rules.notTaken(List.of(new NotTaken("officeId", "7", "The parameter officeId is not supported.")));

        assertAll(
                () -> assertThat(model.effectiveRule(FieldPath.of("officeId"), RuleKind.NOT_TAKEN, RequestValues.none())
                        .map(Rule::getValues)).contains(List.of("7")),
                () -> assertThat(rules.added(TryOutcome.builder().status(400).text("{}")
                        .missing(Map.of("officeId", "integer")).build(), Map.of(), tries).getRequired()).isEmpty());
    }

    @Test
    @DisplayName("After a success the code's rules aren't read: the create is done with its model")
    void readsNoCodeRulesAfterASuccess() {
        final CreateTries tries = tries(fields(field("kind", "integer", "0")));
        final List<String> asked = new ArrayList<>();
        new TriedRules(new CreateRequestRules(), "POST /loans", (ignored, ignoredPaths) -> {
            asked.add("asked");
            return List.of();
        }).added(TryOutcome.builder().status(201).text("{}").build(), Map.of(), tries);

        assertThat(asked).isEmpty();
    }
}
