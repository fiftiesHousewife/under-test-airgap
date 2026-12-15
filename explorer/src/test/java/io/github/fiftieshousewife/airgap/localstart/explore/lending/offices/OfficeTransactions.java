package io.github.fiftieshousewife.airgap.localstart.explore.lending.offices;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Office transactions, as an application whose document gives the body as a single string: the date is read with the
// pattern and the locale sent beside it, so a date sent without either is a 400 saying it requires that parameter,
// and one the pattern can't read a 400 saying it is invalid. The document gives both names examples elsewhere
public final class OfficeTransactions {

    private static final String INSERT = "INSERT INTO m_office_transaction (transaction_date) VALUES (?)";
    private static final String DATE = "transactionDate";
    private final LendingTables tables;
    private final LendingRecord record;

    OfficeTransactions(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new OfficeTransactions(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Object date = body.get(DATE);
        if (date == null) {
            return Response.mandatory(DATE);
        }
        for (final String with : List.of("dateFormat", "locale")) {
            if (body.get(with) == null) {
                return error(String.format(Locale.ROOT,
                        "The parameter `%s` requires a `%s` parameter to be passed with it.", DATE, with));
            }
        }
        try {
            final Locale locale = Locale.forLanguageTag(String.valueOf(body.get("locale")));
            return made(LocalDate.parse(String.valueOf(date), DateTimeFormatter.ofPattern(
                    String.valueOf(body.get("dateFormat")), locale)));
        } catch (DateTimeParseException | IllegalArgumentException unread) {
            return error(String.format(Locale.ROOT, "The parameter `%s` is invalid based on the dateFormat: `%s`.",
                    DATE, body.get("dateFormat")));
        }
    }

    private static Response error(final String message) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("parameterName", DATE);
        error.put("developerMessage", message);
        return Response.invalid(Collections.singletonList(error));
    }

    private Response made(final LocalDate day) throws IOException {
        try {
            final long id = tables.insert("m_office_transaction", Collections.singletonMap("transaction_date", day));
            record.insert(INSERT, Collections.singletonList(day), id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }
}
