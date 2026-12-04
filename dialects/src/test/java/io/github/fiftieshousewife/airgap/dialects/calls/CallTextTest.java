package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.math.BigDecimal;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

// A call in JDBC's escape form gives the procedure's name, its package or schema included, whether it is a function's
// call returning its first parameter, the parameter each index names, and each argument as written, a quoted literal
// kept whole though it holds a comma; SQL that is no such call gives none. A call's value compares with a stub's as
// text, numbers by their value and nulls only with nulls.
class CallTextTest {

    @Test
    void readsACallsProcedureAndArguments() {
        final CallText call = CallText.of(" { CALL hr.pkg.add_job(?, 'a, ''b''', 3, null) } ");
        assertAll(
                () -> assertThat(call.getProcedure()).isEqualTo("hr.pkg.add_job"),
                () -> assertThat(call.getArguments()).containsExactly("?", "'a, ''b'''", "3", "null"),
                () -> assertThat(CallText.literal("'a, ''b'''")).isEqualTo("a, 'b'"),
                () -> assertThat(CallText.literal("?")).isNull(),
                () -> assertThat(CallText.literal("null")).isNull(),
                () -> assertThat(CallText.of("{call list_jobs}").getArguments()).isEmpty(),
                () -> assertThat(CallText.of("{? = call f(?)}").isReturning()).isTrue(),
                () -> assertThat(CallText.of("begin ? := hr.pkg.f(?); end;").isReturning()).isTrue(),
                () -> assertThat(CallText.of("BEGIN hr.pkg.p(1, ?); END").getArguments()).containsExactly("1", "?"),
                () -> assertThat(CallText.of("BEGIN hr.pkg.p(?); hr.pkg.q(?); END;")).isNull(),
                () -> assertThat(CallText.of("{? = call f(?, 1, ?)}").nameAt(3, Arrays.asList(new String[] {"a", "in"},
                        new String[] {"b", "in"}, new String[] {"@C", "out"}))).isEqualTo("c"),
                () -> assertThat(CallText.of("SELECT * FROM jobs")).isNull(),
                () -> assertThat(CallText.of(null)).isNull());
    }

    @Test
    void comparesValuesAsAStubWritesThem() {
        assertAll(
                () -> assertThat(CallValues.text(new BigDecimal("12.50"))).isEqualTo("12.5"),
                () -> assertThat(CallValues.text(true)).isEqualTo("true"),
                () -> assertThat(CallValues.text(null)).isNull(),
                () -> assertThat(CallValues.same("1", "1.0")).isTrue(),
                () -> assertThat(CallValues.same("open", "Open")).isFalse(),
                () -> assertThat(CallValues.same(null, null)).isTrue(),
                () -> assertThat(CallValues.same(null, "x")).isFalse());
    }
}
