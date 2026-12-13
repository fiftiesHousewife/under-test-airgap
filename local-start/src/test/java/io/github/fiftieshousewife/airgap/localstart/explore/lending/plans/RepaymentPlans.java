package io.github.fiftieshousewife.airgap.localstart.explore.lending.plans;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

// Repayment plans, as an application whose validator's code holds every rule on the body (see PlanValidator): the
// document shows only types, and the currency's column holds more than the code takes
public final class RepaymentPlans {

    private static final String INSERT = "INSERT INTO m_repayment_plan (name, frequency, term_in_months, start_day,"
            + " currency) VALUES (?, ?, ?, ?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    RepaymentPlans(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new RepaymentPlans(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        PlanValidator.validateForCreate(body);
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", String.valueOf(body.get("name")));
        row.put("frequency", PlanValidator.whole(body, "frequency"));
        row.put("term_in_months", PlanValidator.whole(body, "termInMonths"));
        row.put("start_day", PlanValidator.whole(body, "startDay"));
        row.put("currency", body.get("currency") == null ? null : String.valueOf(body.get("currency")));
        try {
            final long id = tables.insert("m_repayment_plan", row);
            record.insert(INSERT, new ArrayList<>(row.values()), id);
            return Response.ok(id);
        } catch (SQLException unsaved) {
            throw new IOException(unsaved);
        }
    }
}
