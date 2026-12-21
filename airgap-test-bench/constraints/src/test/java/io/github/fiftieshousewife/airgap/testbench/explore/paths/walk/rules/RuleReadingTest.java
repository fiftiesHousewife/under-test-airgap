package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Apply;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Coded;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Lend;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.SharedCheck;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.objectweb.asm.Type;

class RuleReadingTest {

    private static final String CREATE = "(Ljava/lang/String;)Ljava/util/List;";
    private static final List<PathTo> APPLY = WalkFixtures.walker()
            .paths(Type.getInternalName(Apply.class), "create", CREATE);
    private static final List<PathTo> LEND = WalkFixtures.walker()
            .paths(Type.getInternalName(Lend.class), "create", CREATE);
    private static final RuleReading READING = new RuleReading(WalkFixtures.walker());

    @Test
    @DisplayName("No two rules hold the same check: a site, its code and the fields it checks")
    void givesOneRuleForEachCheck() {
        assertThat(READING.of(APPLY))
                .extracting(r -> r.getSite() + " " + r.getCode() + " " + r.getArguments() + " " + r.getFields())
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("A helper's check gives a rule for each field it checks, and one for a field it checks twice")
    void keepsAHelpersChecksOnTwoFieldsApart() {
        final List<Rule> rules = READING.of(WalkFixtures.walker()
                .paths(Type.getInternalName(SharedCheck.class), "create", CREATE));
        assertThat(rules).extracting(Rule::getFields)
                .containsExactlyInAnyOrder(Collections.singletonList("name"), Collections.singletonList("owner"));
    }

    @Test
    @DisplayName("A field required when another is sent gives a conditionally required rule holding its trigger")
    void holdsAConditionallyRequiredRulesTrigger() {
        final Rule rule = rule(APPLY, "rate.required.when.fixed");
        assertAll(
                () -> assertThat(rule.getKind()).isEqualTo(Category.CONDITIONALLY_REQUIRED),
                () -> assertThat(rule.getTriggers()).isNotEmpty()
                        .allMatch(alternative -> alternative.stream().allMatch(t -> t.contains("body["))),
                () -> assertThat(rule.getCases()).isNotEmpty(),
                () -> assertThat(rule.getStatus()).isBetween(400, 599));
    }

    @Test
    @DisplayName("A rule that a row be found is decided as depending on the database's rows, with the find and its key")
    void decidesARuleOnRowsFromTheRows() {
        final Rule rule = rule(LEND, "product.not.found");
        assertAll(
                () -> assertThat(rule.getKind()).isEqualTo(Category.PREREQUISITE),
                () -> assertThat(rule.getDecided()).isEqualTo(Decided.ON_ROWS),
                () -> assertThat(rule.getWhy()).contains("find"),
                () -> assertThat(rule.getFields()).containsExactly("productId"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"rule.unknown", "basis.not.cash", "count.negative"})
    @DisplayName("A check by an enum's code table, its name or a library's method is decided from the bytecode")
    void decidesKnownCallsFromTheBytecode(final String code) {
        assertThat(rule(WalkFixtures.walker().paths(Type.getInternalName(Coded.class), "create", CREATE), code)
                        .getDecided()).isEqualTo(Decided.FROM_BYTECODE);
    }

    @Test
    @DisplayName("A check on one field alone is a simple rule, decided from the bytecode, listing that field")
    void decidesASimpleRuleFromTheBytecode() {
        final Rule rule = rule(APPLY, "amount.positive");
        assertAll(
                () -> assertThat(rule.getKind()).isEqualTo(Category.SIMPLE),
                () -> assertThat(rule.getDecided()).isEqualTo(Decided.FROM_BYTECODE),
                () -> assertThat(rule.getFields()).containsExactly("amount"));
    }

    @Test
    @DisplayName("A long term is cut to what a person can read, saying how much was cut")
    void cutsALongTerm() {
        final String shown = RuleReading.shown(String.join("", Collections.nCopies(400, "x")));
        assertThat(shown).hasSize(300 + " ... (100 characters more)".length()).endsWith("(100 characters more)");
    }

    @Test
    @DisplayName("A call on a member the body may lack is a rule that ends in a server error, unless the path checked"
            + " the body has it")
    void readsANullUseOfAMemberTheBodyMayLack() {
        final List<Rule> nullUses = READING.of(APPLY)
                .stream()
                .filter(r -> r.getStatus() == 500)
                .collect(Collectors.toList());
        assertAll(
                () -> assertThat(nullUses).anyMatch(r -> r.getFields().contains("locale")),
                () -> assertThat(nullUses).noneMatch(r -> r.getFields().equals(List.of("total"))));
    }

    private static Rule rule(final List<PathTo> paths, final String code) {
        final List<Rule> found = READING.of(paths)
                .stream()
                .filter(r -> r.getArguments().contains("\"" + code + "\""))
                .collect(Collectors.toList());
        assertThat(found).as(code).hasSize(1);
        return found.get(0);
    }
}
