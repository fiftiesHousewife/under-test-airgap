package io.github.fiftieshousewife.airgap.localstart.explore.lending.standingorders;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

// Standing orders, as an application whose body Bean Validation checks: a currency of three letters at most and a
// number of months from 1 to 36, which only the body's class declares. Any value outside them is one 400 that names
// no field, as a handler of the validation's exception that hides its details writes it
public final class StandingOrders {

    private static final String INSERT = "INSERT INTO m_standing_order (currency, months) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    StandingOrders(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new StandingOrders(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Object currency = body.get("currency");
        final Optional<Long> months = BodyValues.wholeNumber(body, "months");
        if (!isValid(currency, months)) {
            return Response.invalid(Collections.singletonList(Collections.singletonMap("message",
                    "Validation failed")));
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("currency", String.valueOf(currency));
        row.put("months", months.get());
        try {
            final long id = tables.insert("m_standing_order", row);
            record.insert(INSERT, new ArrayList<>(row.values()), id);
            return Response.ok(id);
        } catch (SQLException unsaved) {
            throw new IOException(unsaved);
        }
    }

    private static boolean isValid(final Object currency, final Optional<Long> months) {
        return currency != null && String.valueOf(currency).length() <= PostStandingOrdersRequest.CURRENCY_LETTERS
                && months.filter(StandingOrders::inRange).isPresent();
    }

    private static boolean inRange(final long months) {
        return months >= 1 && months <= PostStandingOrdersRequest.MOST_MONTHS;
    }
}
