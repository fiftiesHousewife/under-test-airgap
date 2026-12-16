package io.github.fiftieshousewife.airgap.testbench.explore.lending.products;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.RecordedInserts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Loan purposes, each with a code from a closed set only the code holds: the document gives the code no allowed
// values and an example outside them, the column takes any text, and a code outside them is a 400 the application
// writes itself, with no exception, naming no field and quoting no value. Only the comparison shows the set
public final class LoanPurposes {

    private static final List<String> CODES = Collections.unmodifiableList(Arrays.asList("AGRICULTURE", "EDUCATION",
            "HOUSING"));
    private static final String INSERT = "INSERT INTO m_loan_purpose (code, name) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    LoanPurposes(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new LoanPurposes(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Object code = body.get("purposeCode");
        if (code == null) {
            return Response.mandatory("purposeCode");
        }
        if (!record.comparisons().among("getPurposeCode", code, CODES)) {
            return Response.noneFound("The request isn't valid");
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("code", String.valueOf(code));
        row.put("name", body.get("name") == null ? null : String.valueOf(body.get("name")));
        return new RecordedInserts(tables, record).insert("m_loan_purpose", INSERT, row);
    }
}
