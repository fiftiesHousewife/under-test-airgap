package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A metadata pattern's % matches any run of characters and _ any one, in any case, and any other character only
// itself; nothing matches a missing name. A parameter's type is read without its size, one not known as OTHER, and a
// cursor is any REF CURSOR, SYS_REFCURSOR or CURSOR.
class ProcedureNamesTest {

    @Test
    void matchesAPatternAsDatabaseMetadataDoes() {
        assertAll(
                () -> assertThat(ProcedureNames.like("post%", "POST_INVOICE")).isTrue(),
                () -> assertThat(ProcedureNames.like("p_st", "post")).isTrue(),
                () -> assertThat(ProcedureNames.like("p.st", "post")).isFalse(),
                () -> assertThat(ProcedureNames.like("post", "posts")).isFalse(),
                () -> assertThat(ProcedureNames.like("x", null)).isFalse(),
                () -> assertThat(ProcedureNames.like(null, null)).isTrue());
    }

    @Test
    void readsATypesCodeAndWhetherItIsACursor() {
        assertAll(
                () -> assertThat(ProcedureTypes.codeOf("VARCHAR2 (20)")).isEqualTo(12),
                () -> assertThat(ProcedureTypes.codeOf("geometry")).isEqualTo(ProcedureTypes.OTHER),
                () -> assertThat(ProcedureTypes.codeOf(null)).isEqualTo(ProcedureTypes.OTHER),
                () -> assertThat(ProcedureTypes.isCursor("SYS_REFCURSOR")).isTrue(),
                () -> assertThat(ProcedureTypes.isCursor("ref cursor")).isTrue(),
                () -> assertThat(ProcedureTypes.isCursor("CURSOR")).isTrue(),
                () -> assertThat(ProcedureTypes.isCursor("integer")).isFalse(),
                () -> assertThat(ProcedureTypes.isCursor(null)).isFalse());
    }
}
