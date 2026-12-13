package io.github.fiftieshousewife.airgap.localstart.explore.lending.transfers;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Errors;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// Account transfers, as an application whose validator parses each id as it reads it: the office id goes through
// Long.valueOf before anything is checked, so text there is a 500 from the NumberFormatException; then each field left
// out, and an amount that isn't a number, is listed in one 400. The document types both as text, with no example
public final class AccountTransfers {

    private static final String INSERT = "INSERT INTO m_account_transfer (from_office_id, amount, description)"
            + " VALUES (?, ?, ?)";
    private static final Errors ERRORS = new Errors("accounttransfer");
    private static final String WHOLE = ".0";
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+(\\.\\d+)?");
    private final LendingTables tables;
    private final LendingRecord record;

    AccountTransfers(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new AccountTransfers(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Long office = idOf(body.get("fromOfficeId"));
        final Object amount = body.get("transferAmount");
        final Object description = body.get("transferDescription");
        final List<Map<String, Object>> errors = new ArrayList<>();
        mandatory(errors, "fromOfficeId", office);
        mandatory(errors, "transferAmount", amount);
        if (amount != null && !DECIMAL.matcher(String.valueOf(amount)).matches()) {
            errors.add(ERRORS.invalidDecimal("transferAmount", amount));
        }
        mandatory(errors, "transferDescription", description);
        if (!errors.isEmpty()) {
            return Response.invalid(errors);
        }
        return made(List.of(office, new BigDecimal(String.valueOf(amount)), description));
    }

    private static void mandatory(final List<Map<String, Object>> errors, final String field, final Object value) {
        if (value == null || String.valueOf(value).trim().isEmpty()) {
            errors.add(ERRORS.mandatory(field));
        }
    }

    private Response made(final List<Object> values) throws IOException {
        try {
            final Map<String, Object> row = new LinkedHashMap<>();
            row.put("from_office_id", values.get(0));
            row.put("amount", values.get(1));
            row.put("description", values.get(2));
            final long id = tables.insert("m_account_transfer", row);
            record.insert(INSERT, values, id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    // As a JSON reader that gives a number's text, 1 for 1.0, and Long.valueOf parses it
    private static Long idOf(final Object value) {
        if (value == null) {
            return null;
        }
        final String text = String.valueOf(value);
        return Long.valueOf(text.endsWith(WHOLE) ? text.substring(0, text.length() - WHOLE.length()) : text);
    }
}
