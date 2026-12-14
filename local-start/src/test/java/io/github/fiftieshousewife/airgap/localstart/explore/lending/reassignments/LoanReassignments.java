package io.github.fiftieshousewife.airgap.localstart.explore.lending.reassignments;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

// Loans reassigned in bulk, as an application whose document gives the body as a single string: the loans are a list
// of loan ids, read through a JSON helper that throws when the value is text, so a body sending loans as text is a
// server error. Each loan is a loan's id, which must exist, and a field it doesn't take is a 400 naming it
public final class LoanReassignments {

    private static final String LOANS = "loans";
    private static final Set<String> TAKEN = new HashSet<>(Arrays.asList(LOANS, "fromLoanOfficerId",
            "toLoanOfficerId", "assignmentDate", "dateFormat", "locale"));
    private static final Pattern WHOLE = Pattern.compile("\\d{1,18}");
    private static final String LOAN = "SELECT * FROM m_loan WHERE id = ?";
    private static final String INSERT = "INSERT INTO m_loan_reassignment (loan_id) VALUES (?)";
    private final LendingTables tables;
    private final LendingRecord record;

    LoanReassignments(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new LoanReassignments(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<?> unsupported = body.keySet().stream().filter(field -> !TAKEN.contains(field)).findFirst();
        return unsupported.isPresent() ? Response.unsupported(String.valueOf(unsupported.get()), "") : listed(body);
    }

    private Response listed(final Map<?, ?> body) throws IOException {
        final List<?> loans = JsonArrays.arrayNamed(LOANS, body);
        if (loans == null || loans.isEmpty()) {
            return Response.mandatory(LOANS);
        }
        final String loan = idOf(loans.get(0));
        return WHOLE.matcher(loan).matches() ? reassigning(loan) : Response.notANumber(LOANS, loan);
    }

    // An id as a JSON reader gives it: a number, whole, or text
    private static String idOf(final Object item) {
        return item instanceof Number ? String.valueOf(((Number) item).longValue()) : String.valueOf(item);
    }

    private Response reassigning(final String loan) throws IOException {
        try {
            final List<Map<String, Object>> found = tables.query(LOAN, "m_loan", Long.valueOf(loan));
            record.query(LOAN, List.of(loan), found);
            return found.isEmpty() ? Response.missing("Loan", loan) : reassigned(found.get(0).get("m_loan.id"));
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response reassigned(final Object loan) throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("loan_id", loan);
        final long id = tables.insert("m_loan_reassignment", row);
        record.insert(INSERT, Collections.singletonList(loan), id);
        return Response.ok(id);
    }
}
