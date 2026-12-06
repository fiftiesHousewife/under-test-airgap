package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A call in JDBC's escape form gives the procedure's name, its package or schema included, whether it is a function's
// call returning its first parameter, the parameter each index names, and each argument as written, a quoted literal
// kept whole though it holds a comma; SQL that is no such call gives none. A call's value compares with a stub's as
// text, numbers by their value and nulls only with nulls. A Transact-SQL EXEC gives the same, each argument by position
// or by its parameter's name, brackets and N's prefix dropped; an EXEC keeping its status in a variable, impersonating
// a user or running SQL it is given is no call.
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
    void readsATransactSqlExecByPositionOrByName() {
        final CallText exec = CallText.of(
                "EXECUTE [dbo].[post_invoice] @due = ?, @customer_id = N'c7', @id = ? OUTPUT;");
        final List<String[]> parameters = Arrays.asList(new String[] {"@customer_id", "in"},
                new String[] {"@id", "out"}, new String[] {"@due", "in"});
        assertAll(
                () -> assertThat(exec.getProcedure()).isEqualTo("dbo.post_invoice"),
                () -> assertThat(exec.getArguments()).containsExactly("?", "'c7'", "?"),
                () -> assertThat(exec.nameAt(1, parameters)).isEqualTo("due"),
                () -> assertThat(exec.nameAt(2, parameters)).isEqualTo("id"),
                () -> assertThat(exec.values(parameters, Collections.singletonMap(1, "2030-01-31")))
                        .containsEntry("customer_id", "c7").containsEntry("due", "2030-01-31"),
                () -> assertThat(CallText.of("exec list_jobs").getArguments()).isEmpty(),
                () -> assertThat(CallText.of("exec post_invoice 7, ?").getArguments()).containsExactly("7", "?"),
                () -> assertThat(CallText.of("EXEC @status = post_invoice 7")).isNull(),
                () -> assertThat(CallText.of("EXECUTE AS USER = 'auditor'")).isNull(),
                () -> assertThat(CallText.of("EXEC ('SELECT 1')")).isNull());
    }

    @Test
    void leavesOutAnExecsArgumentsThatNameOrReachNoParameter() {
        final List<String[]> parameters = Collections.singletonList(new String[] {"@customer_id", "in"});
        assertAll(
                () -> assertThat(CallText.of("exec p ?, ?, @other = 1").values(parameters,
                        Collections.singletonMap(1, "c9"))).containsOnly(entry("customer_id", "c9")),
                () -> assertThat(CallText.of("exec p ?, @other = ?").nameAt(2, parameters)).isNull(),
                () -> assertThat(CallText.of("exec p ?").nameAt(2, parameters)).isNull());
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
