package io.github.fiftieshousewife.airgap.localstart.explore.lending.searches;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ServerError;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// A search whose body is read into a class (see AdHocQuery), as an application binding JSON to its own classes does: a
// date not written as ISO writes it fails the whole body, with a message that names no field, though the body holds a
// date pattern of its own. Its report divides what the loans owe by what they are expected to repay: with no date to
// filter by, it reads every loan, none or those the run made, which are expected to repay nothing, and H2 divides by
// zero, a server error; with a date it reads only the loans approved since, which none of them is
public final class Searches {

    private static final String UNREAD = "The referenced JSON data is invalid, validate date format as yyyy-MM-dd or"
            + " other cases like String instead of Number";
    private static final String REPORT = "SELECT COALESCE(SUM(total_outstanding), 0) * 100"
            + " / COALESCE(SUM(total_expected_repayment), 0) AS percent_out FROM m_loan";
    private static final String SINCE = "SELECT SUM(COALESCE(total_outstanding, 0)) * 100"
            + " / SUM(COALESCE(total_expected_repayment, 0)) AS percent_out FROM m_loan WHERE approvedon_date >= ?";
    private final LendingTables tables;
    private final LendingRecord record;

    Searches(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Searches(tables, record)::search;
    }

    Response search(final Map<?, ?> body) throws IOException {
        final Object date = body.get("loanFromDate");
        if (date != null && !isIso(String.valueOf(date))) {
            return Response.noneFound(UNREAD);
        }
        return reported(date == null ? Collections.emptyList() : Collections.singletonList(String.valueOf(date)));
    }

    // The report on the loans, from the date sent, if one was
    @SuppressFBWarnings(value = "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING",
            justification = "One of the mock's own two statements")
    private Response reported(final List<Object> values) throws IOException {
        final String sql = values.isEmpty() ? REPORT : SINCE;
        try {
            record.query(sql, values, tables.query(sql, "m_loan", values));
            return Response.ok(1);
        } catch (SQLException failed) {
            record.failed(sql, values, failed.getErrorCode());
            throw new Response.Rejected(ServerError.response(), String.format(Locale.ROOT,
                    "PreparedStatementCallback; %s", failed.getMessage()), failed);
        }
    }

    private static boolean isIso(final String date) {
        try {
            LocalDate.parse(date);
            return true;
        } catch (DateTimeParseException unread) {
            return false;
        }
    }
}
