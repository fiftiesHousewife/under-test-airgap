package io.github.fiftieshousewife.airgap.localstart.schemas.check;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import java.io.File;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

// The summary shows, by class, method and line and each once, the code whose statements may need a dialect rule, a
// syntax error or a function H2 lacks, and only counts those with a table or column that isn't there, a condition left
// empty or a sort by a value the explorer sent, which the real database rejects too
class CheckSummaryTest {

    private static final Checked CHECKED = new Checked(new File("schema.sql"), Arrays.asList("2.5.252",
            "a\t90022\tFunction \"date\" not found", "b\t90022\tFunction \"date\" not found",
            "c\t42001\tSyntax error", "d\t42122\tColumn \"airgap\" not found", "e\t0\t",
            "f\t42001\tSyntax error", "g\t42001\tSyntax error", "h\t42001\tSyntax error",
            "i\t42001\tSyntax error"));

    private static String statement(final String id, final String caller) {
        return statement(id, caller, "SELECT 1");
    }

    private static String statement(final String id, final String caller, final String sql) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"dialect\":\"postgresql\",\"sql\":\"" + sql
                + "\",\"caller\":\"" + caller + "\"}";
    }

    @Test
    void namesTheCodeThatMayNeedARuleAndCountsTheRestAsTheApplicationsWhereAConditionIsEmpty() {
        final Recorded recorded = Recorded.of(Arrays.asList(
                statement("a", "com.example.Charges.find(Charges.java:202)"),
                statement("b", "com.example.Charges.find(Charges.java:202)"),
                statement("c", "com.example.Jobs.date(Jobs.java:9)"),
                statement("d", "com.example.Pages.fetch(Pages.java:44)"),
                statement("e", "com.example.Pages.fetch(Pages.java:44)"),
                statement("f", "com.example.Pages.fetch(Pages.java:44)", "select id from t where and t.code = ?"),
                statement("g", "com.example.Pages.sorted(Pages.java:50)", "select id from t order by agl91q @ x"),
                statement("h", "com.example.Pages.sorted(Pages.java:50)", "select id from t order by ?"),
                statement("i", "com.example.Mail.find(Mail.java:7)", "select id from mail m and m.day >= ?")),
                "postgresql");
        assertThat(CheckSummary.of(CHECKED, recorded, "Billing")).isEqualTo("1 of 9 statements compile in H2"
                + " (h2-compatibility.json)\n  airgap's to fix, a dialect rule may be missing: Charges.find:202"
                + "\n  airgap's to fix, a dialect rule may be missing: Jobs.date:9\n  5 more are Billing's: SQL no"
                + " database accepts, or a table or column that isn't there, from a mistake in Billing or a value the"
                + " explorer sent it");
    }
}
