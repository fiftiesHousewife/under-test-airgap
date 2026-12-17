package io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Fixed deposit products, whose chart's first range must start its period and its amount at 1 or 0, as a lending
// application's chart validator checks them: the period through the getter its persistence library wove into the
// slab, after a check that the period doesn't start after it ends. A start elsewhere fails a rule that names no field,
// its arguments the two starts as sent. The document has no example for the period's start, ends it at 90 and starts
// the amount at 1000. A chart's fromDate needs a dateFormat in the chart beside it, which the document leaves out, as
// the product's own dateFormat is not the chart's
public final class DepositProducts {

    private static final String INSERT = "INSERT INTO m_deposit_product (name) VALUES (?)";
    private static final String PERIOD_READ = "_persistence_get_fromPeriod";
    private final LendingTables tables;
    private final LendingRecord record;

    DepositProducts(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new DepositProducts(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("name") == null) {
            return Response.mandatory("name");
        }
        final Optional<Response> fault = chartFault(firstOf(body.get("charts")));
        if (fault.isPresent()) {
            return fault.get();
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", String.valueOf(body.get("name")));
        try {
            final long id = tables.insert("m_deposit_product", row);
            record.insert(INSERT, Collections.singletonList(row.get("name")), id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    private Optional<Response> chartFault(final Map<?, ?> chart) throws IOException {
        if (chart.get("fromDate") != null && chart.get("dateFormat") == null) {
            return invalid(DepositDates.formatNeeded());
        }
        final Map<?, ?> slab = firstOf(chart.get("chartSlabs"));
        if (startsAfterItEnds(slab)) {
            return invalid(DepositDates.fromAfterTo());
        }
        return startFault(slab.get("fromPeriod"), slab.get("amountRangeFrom"));
    }

    private Optional<Response> startFault(final Object from, final Object amount) throws IOException {
        return startsAtOneOrZero(PERIOD_READ, from) && startsAtOneOrZero(null, amount) ? Optional.empty()
                : invalid(DepositDates.startIncorrect(from, amount));
    }

    private boolean startsAfterItEnds(final Map<?, ?> slab) throws IOException {
        return slab.get("fromPeriod") != null && slab.get("toPeriod") != null
                && record.comparisons().greater("intValue", slab.get("fromPeriod"), slab.get("toPeriod"));
    }

    private boolean startsAtOneOrZero(final String read, final Object start) throws IOException {
        return start == null || record.comparisons().equalTo(read, start, "1")
                || record.comparisons().equalTo(read, start, "0");
    }

    private static Optional<Response> invalid(final Map<String, Object> error) {
        return Optional.of(Response.invalid(Collections.singletonList(error)));
    }

    private static Map<?, ?> firstOf(final Object list) {
        return list instanceof List && !((List<?>) list).isEmpty() && ((List<?>) list).get(0) instanceof Map
                ? (Map<?, ?>) ((List<?>) list).get(0) : Collections.emptyMap();
    }
}
