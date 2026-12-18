package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static io.github.fiftieshousewife.airgap.testbench.explore.rules.ReferenceRules.model;
import static io.github.fiftieshousewife.airgap.testbench.explore.rules.ReferenceRules.rule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A conflict is resolved by sending a value every stating source takes where one exists, and settled by"
        + " the body of the create's first success")
class ResolutionTest {

    @Test
    @DisplayName("A column shorter than the document allows decides the length sent, though the document ranks below")
    void sendsTheTighterBoundAcrossRanks() {
        assertThat(model(rule("maxLength", RuleSource.DATABASE_SCHEMA, "8"), rule("maxLength", RuleSource.API_DOCUMENT,
                "5")).effectiveRule(FieldPath.of("loan.reference"), RuleKind.MAX_LENGTH, RequestValues.none())
                        .map(Rule::getValues))
                .contains(List.of("5"));
    }

    @Test
    @DisplayName("Closed sets that share values decide together; ones that share none leave the firmest to decide")
    void sendsTheSharedValuesElseTheFirmestSet() {
        assertAll(
                () -> assertThat(model(rule("enum", RuleSource.BYTECODE, "FLAT", "DECLINING"),
                        rule("enum", RuleSource.API_DOCUMENT, "DECLINING", "BALLOON"))
                        .effectiveRule(FieldPath.of("loan.reference"), RuleKind.ENUM, RequestValues.none())
                                .map(Rule::getValues))
                        .contains(List.of("DECLINING")),
                () -> assertThat(model(rule("enum", RuleSource.API_DOCUMENT, "BALLOON"),
                        rule("enum", RuleSource.BYTECODE, "FLAT"))
                        .effectiveRule(FieldPath.of("loan.reference"), RuleKind.ENUM, RequestValues.none())
                                .map(Rule::getValues))
                        .contains(List.of("FLAT")));
    }

    @Test
    @DisplayName("A success meeting both rules settles the conflict as met by both; one meeting only the looser shows"
            + " the stricter source is wrong")
    void settlesEachConflictByTheFirstSuccess() {
        final CreateRequestRules both = model(rule("maxLength", RuleSource.DATABASE_SCHEMA, "3"),
                rule("maxLength", RuleSource.API_DOCUMENT, "5"));
        final CreateRequestRules looser = model(rule("enum", RuleSource.BYTECODE, "FLAT"),
                rule("enum", RuleSource.API_DOCUMENT, "FLAT", "BALLOON"));
        final CreateRequestRules unsettled = model(rule("required", RuleSource.BYTECODE),
                rule("maxLength", RuleSource.API_DOCUMENT, "5"));

        assertAll(
                () -> assertThat(both.conflicts(List.of(sent("abc"), sent("abcde"))))
                        .extracting(Conflict::getResolution)
                        .containsExactly(Resolution.MET_BY_BOTH),
                () -> assertThat(looser.conflicts(List.of(sent("BALLOON"))))
                        .extracting(Conflict::getResolution)
                        .containsExactly(Resolution.LOOSER_HELD),
                () -> assertThat(unsettled.conflicts(List.of()))
                        .extracting(Conflict::getResolution)
                        .containsExactly(Resolution.OPEN));
    }

    private static RequestValues sent(final String reference) {
        return RequestValues.of(Map.of("loan.reference", reference));
    }
}
