package io.github.fiftieshousewife.airgap.testbench.explore.lending.deposits;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Fixed deposit products, whose chart's first range must start at 0: one that starts elsewhere fails a rule that
// names no field, its arguments the start expected and the start sent, as a lending application's chart validator
// writes it. The document's example starts the range at 1000. A chart's fromDate needs a dateFormat in the chart
// beside it, which the document leaves out, as the product's own dateFormat is not the chart's
public final class DepositProducts {

    private static final String INSERT = "INSERT INTO m_deposit_product (name) VALUES (?)";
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

    private static Optional<Response> chartFault(final Map<?, ?> chart) {
        if (chart.get("fromDate") != null && chart.get("dateFormat") == null) {
            return Optional.of(Response.invalid(Collections.singletonList(DepositDates.formatNeeded())));
        }
        final Object start = firstOf(chart.get("chartSlabs")).get("amountRangeFrom");
        return startsAtZero(start) ? Optional.empty() : Optional.of(startIncorrect(start));
    }

    private static boolean startsAtZero(final Object start) {
        return start != null && new BigDecimal(String.valueOf(start)).signum() == 0;
    }

    private static Map<?, ?> firstOf(final Object list) {
        return list instanceof List && !((List<?>) list).isEmpty() && ((List<?>) list).get(0) instanceof Map
                ? (Map<?, ?>) ((List<?>) list).get(0) : Collections.emptyMap();
    }

    private static Response startIncorrect(final Object start) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("developerMessage", "Failed data validation due to: chart.slabs.range.start.incorrect.");
        error.put("args", Arrays.asList(Collections.emptyMap(),
                Collections.singletonMap("value", Arrays.asList(0, start))));
        return Response.invalid(Collections.singletonList(error));
    }
}
