package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A loan's charges: each made for a loan that exists, and read by the loan's id and its own together, as an
// application checks that the charge in the path belongs to the loan in the path. A command on one, named in the
// query, waives it; pay, which the document lists first, needs a savings account no loan here has.
final class LoanCharges {

    private static final String SELECT_CHARGE =
            "SELECT id, loan_id, amount FROM m_loan_charge WHERE id = ? AND loan_id = ?";
    private static final Pattern COMMAND_IN_QUERY = Pattern.compile("^(?:.*&)?command=([^&]*).*$");
    private static final Pattern WHOLE = Pattern.compile("\\d+");
    private final Map<Long, Map<String, Object>> rows = new TreeMap<>();
    private final Lending lending;
    private final LendingRecord record;
    private long lastKey;

    LoanCharges(final Lending lending, final LendingRecord record) {
        this.lending = lending;
        this.record = record;
    }

    Response create(final Matcher path, final Map<?, ?> body) throws IOException {
        if (!lending.loanExists(path.group(1))) {
            return Response.missing("Loan", path.group(1));
        }
        final Optional<Long> amount = BodyValues.wholeNumber(body, "amount");
        if (!amount.isPresent()) {
            return Response.mandatory("amount");
        }
        final long id = ++lastKey;
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("loan_id", Long.parseLong(path.group(1)));
        row.put("amount", amount.get());
        rows.put(id, row);
        record.insert("INSERT INTO m_loan_charge (loan_id, amount) VALUES (?, ?)",
                Arrays.asList(row.get("loan_id"), amount.get()), id);
        return Response.ok(id);
    }

    Response read(final Matcher path) throws IOException {
        final String loan = path.group(1);
        final String charge = path.group(2);
        if (!lending.loanExists(loan)) {
            return Response.missing("Loan", loan);
        }
        final List<Map<String, Object>> found = new ArrayList<>();
        rows.values().stream().filter(row -> String.valueOf(row.get("id")).equals(charge)
                && String.valueOf(row.get("loan_id")).equals(loan)).forEach(row -> found.add(qualified(row)));
        record.query(SELECT_CHARGE, Arrays.asList(bound(charge), bound(loan)), found);
        return found.isEmpty() ? Response.missing(String.format(Locale.ROOT, "Charge for loan %s", loan), charge)
                : Response.ok((Long) found.get(0).get("m_loan_charge.id"));
    }

    Response command(final Matcher path, final String query) throws IOException {
        final Response found = read(path);
        return found.getStatus() == 200 ? commanded(path, query == null ? ""
                : COMMAND_IN_QUERY.matcher(query).replaceFirst("$1"), found) : found;
    }

    private Response commanded(final Matcher path, final String command, final Response found) throws IOException {
        if ("pay".equals(command)) {
            return Response.ruleBroken("Loan Charge can be paid only if the loan is linked with a savings account");
        }
        if (!"waive".equals(command)) {
            return Response.unsupportedValue("command", command);
        }
        record.update("UPDATE m_loan_charge SET waived = TRUE WHERE id = ?",
                Collections.singletonList(bound(path.group(2))), 1);
        return found;
    }

    private static Map<String, Object> qualified(final Map<String, Object> row) {
        final Map<String, Object> named = new LinkedHashMap<>();
        row.forEach((column, value) -> named.put("m_loan_charge." + column, value));
        return named;
    }

    // A path's value as the application binds it: a number if it reads as one
    private static Object bound(final String value) {
        return WHOLE.matcher(value).matches() ? (Object) Long.parseLong(value) : value;
    }
}
