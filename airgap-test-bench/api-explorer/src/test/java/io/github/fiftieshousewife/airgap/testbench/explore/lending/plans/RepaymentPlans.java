package io.github.fiftieshousewife.airgap.testbench.explore.lending.plans;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Repayment plans, as an application whose validator's code holds every rule on the body (see PlanValidator): the
// document shows only types, and the currency's column holds more than the code takes. An optional reference, which
// the document leaves out, names a plan made before. An accounting rule of 1 to 3, which the document shows with no
// example, needs an expense account at 3, accrual accounting, which no message names
public final class RepaymentPlans {

    private static final List<String> TAKEN = Arrays.asList("name", "frequency", "termInMonths", "startDay",
            "currency", "reference", "accountingRule", "expenseAccountId");
    private static final String INSERT = "INSERT INTO m_repayment_plan (name, frequency, term_in_months, start_day,"
            + " currency) VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_NAMED = "SELECT * FROM m_repayment_plan WHERE name = ?";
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
        if (!supported(body)) {
            return Response.json(400, Map.of("error", "Malformed request"));
        }
        PlanValidator.validateForCreate(body);
        referred(body);
        if (!PlanAccounting.isComplete(body)) {
            return Response.ruleBroken("Accrual accounting needs an expense account");
        }
        final Map<String, Object> row = rowOf(body);
        try {
            final long id = tables.insert("m_repayment_plan", row);
            record.insert(INSERT, new ArrayList<>(row.values()), id);
            return Response.ok(id);
        } catch (SQLException unsaved) {
            record.failed(INSERT, new ArrayList<>(row.values()), unsaved.getErrorCode());
            return Response.dataIntegrity(null);
        }
    }

    private boolean supported(final Map<?, ?> body) throws IOException {
        for (final Object field : body.keySet()) {
            if (!record.comparisons().among(null, field, TAKEN)) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, Object> rowOf(final Map<?, ?> body) {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", String.valueOf(body.get("name")));
        row.put("frequency", PlanValidator.whole(body, "frequency"));
        row.put("term_in_months", PlanValidator.whole(body, "termInMonths"));
        row.put("start_day", PlanValidator.whole(body, "startDay"));
        row.put("currency", body.get("currency") == null ? null : String.valueOf(body.get("currency")));
        return row;
    }

    // A reference names a plan made before, read as from a cache, so no SQL shows it
    private void referred(final Map<?, ?> body) throws IOException {
        try {
            final List<String> errors = new ArrayList<>();
            if (body.containsKey("reference")
                    && tables.query(SELECT_NAMED, "m_repayment_plan", body.get("reference")).isEmpty()) {
                errors.add("reference");
            }
            PlanValidator.throwIfAny(errors);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }
}
