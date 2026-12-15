package io.github.fiftieshousewife.airgap.localstart.explore.lending.offices;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.RecordedInserts;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

// Branches, each with a code it requires, of eight characters at most, that no other branch has: the document's
// example code is longer, and the head office, made before, holds the example cut to eight. Each failed INSERT is
// recorded with the database's code, and the response holds only a plain message
public final class Branches {

    private static final String INSERT = "INSERT INTO m_branch (code, name) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    Branches(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Branches(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("branchCode") == null) {
            return Response.mandatory("branchCode");
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("code", String.valueOf(body.get("branchCode")));
        row.put("name", body.get("name") == null ? null : String.valueOf(body.get("name")));
        return new RecordedInserts(tables, record).insert("m_branch", INSERT, row);
    }
}
