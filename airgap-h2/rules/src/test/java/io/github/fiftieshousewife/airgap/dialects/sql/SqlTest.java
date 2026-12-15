package io.github.fiftieshousewife.airgap.dialects.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// SQL is built from constant templates and typed parts: a name read from a database reaches it only quoted, a value
// only as a literal, and a quoted name or a statement joined into a template by mistake is caught
class SqlTest {

    @Test
    void quotesANameAndAValueAndFillsEachPlaceInOrder() {
        final Sql sql = Sql.of("SELECT {} FROM {} WHERE {} = {} AND n > {}", Sql.name("na\"me"),
                Sql.name("public", "order"), Sql.name("note"), Sql.text("it's"), Sql.number(42));
        assertThat(sql).hasToString(
                "SELECT \"na\"\"me\" FROM \"public\".\"order\" WHERE \"note\" = 'it''s' AND n > 42");
    }

    @Test
    void takesStringLiteralsInATemplate() {
        assertThat(Sql.of("SELECT 1 WHERE x IN ('PRIMARY KEY', 'it''s')"))
                .hasToString("SELECT 1 WHERE x IN ('PRIMARY KEY', 'it''s')");
    }

    @Test
    void rejectsATemplateHoldingAQuotedNameASemicolonOrAComment() {
        assertAll(
                () -> assertThatThrownBy(() -> Sql.of("DELETE FROM \"users\"")).isInstanceOf(
                        IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> Sql.of("SELECT 1; DROP TABLE t")).isInstanceOf(
                        IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> Sql.of("SELECT 1 -- note")).isInstanceOf(
                        IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> Sql.of("SELECT 'open")).isInstanceOf(
                        IllegalArgumentException.class));
    }

    @Test
    void rejectsPartsAndPlacesThatDifferInNumber() {
        assertAll(
                () -> assertThatThrownBy(() -> Sql.of("SELECT {}")).isInstanceOf(IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> Sql.of("SELECT 1", Sql.number(1)))
                        .isInstanceOf(IllegalArgumentException.class));
    }

    @Test
    void takesOnlyPlainNamesSeparatorsAndTableReferencesOfTheirOwnShape() {
        assertAll(
                () -> assertThat(Sql.joined(" AND ", Arrays.asList(Sql.plain("A_1"), Sql.reference("s.\"t\""))))
                        .hasToString("A_1 AND s.\"t\""),
                () -> assertThatThrownBy(() -> Sql.plain("a b")).isInstanceOf(IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> Sql.joined("; ", Arrays.asList(Sql.number(1))))
                        .isInstanceOf(IllegalArgumentException.class),
                () -> assertThatThrownBy(() -> Sql.reference("t WHERE 1 = 1"))
                        .isInstanceOf(IllegalArgumentException.class));
    }
}
