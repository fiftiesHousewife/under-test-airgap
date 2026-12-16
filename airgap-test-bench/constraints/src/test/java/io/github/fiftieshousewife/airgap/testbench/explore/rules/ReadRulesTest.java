package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.Comparison;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Each source's findings as rules: a try's comparisons as a closed set for each field's whole path, so two nested
// fields with the same last part stay apart, and a field's declared constraints as one rule for each
class ReadRulesTest {

    private static Comparison equalsOf(final String read, final String sent, final String wanted) {
        return new Comparison("equals", read, Arrays.asList(sent, wanted), Collections.emptyList());
    }

    private static Rule enumOf(final String path, final String... values) {
        return Rule.builder().path(path).keyword("enum").values(List.of(values)).evidence(Evidence.COMPARISON)
                .where("r-1").build();
    }

    @Test
    void keepsTwoNestedFieldsWithTheSameLastPartApart() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("loan.type", "m-1");
        body.put("charge.type", "m-2");
        assertThat(ReadRules.compared(List.of(equalsOf(null, "m-1", "LOAN"), equalsOf(null, "m-2", "FEE")), body,
                "r-1")).containsExactly(enumOf("loan.type", "LOAN"), enumOf("charge.type", "FEE"));
    }

    @Test
    void findsAFieldByItsGetterOnlyWhenOneFieldHasThatName() {
        final Map<String, String> body = Map.of("loan.rank", "1", "code", "1");
        assertThat(ReadRules.compared(List.of(equalsOf("getRank", "1", "2")), body, "r-1"))
                .containsExactly(enumOf("loan.rank", "2"));
    }

    @Test
    void findsNoFieldByAGetterTwoFieldsAreNamedAs() {
        final Map<String, String> body = Map.of("loan.rank", "1", "fee.rank", "1");
        assertThat(ReadRules.compared(List.of(equalsOf("getRank", "1", "2")), body, "r-1")).isEmpty();
    }

    @Test
    void makesARuleOfEachDeclaredConstraint() {
        final Rule about = Rule.builder().path("code").keyword("").evidence(Evidence.BYTECODE).where("a.B").build();
        assertThat(ReadRules.declared(new Declared(true, Map.of("maxLength", "8"), List.of("A", "B")), about))
                .extracting(Rule::getKeyword, Rule::getValues).containsExactly(
                        tuple("required", List.of()),
                        tuple("maxLength", List.of("8")),
                        tuple("enum", List.of("A", "B")));
    }
}
