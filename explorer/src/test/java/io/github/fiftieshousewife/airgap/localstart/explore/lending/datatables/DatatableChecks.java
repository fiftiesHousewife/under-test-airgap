package io.github.fiftieshousewife.airgap.localstart.explore.lending.datatables;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Checks that an entity's datatable is filled in, as an application that registers its datatables in a table no
// request makes rows in: the datatable is looked up by its name in a correlated subquery that writes the name's column
// without its table, beside a table of its own, so only the schema says which table the row is in
public final class DatatableChecks {

    private static final String NAME = "datatableName";
    private static final String REGISTERED = "SELECT application_table_name FROM x_registered_table WHERE EXISTS("
            + "SELECT 1 FROM m_branch b WHERE b.code = 'HEAD_OFF' AND registered_table_name = ?)";
    private static final String INSERT = "INSERT INTO m_entity_datatable_check (x_registered_table_name) VALUES (?)";
    private final LendingTables tables;
    private final LendingRecord record;

    DatatableChecks(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new DatatableChecks(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Object name = body.get(NAME);
        if (name == null) {
            return Response.mandatory(NAME);
        }
        try {
            final List<Map<String, Object>> found = tables.query(REGISTERED, "x_registered_table", name);
            record.query(REGISTERED, List.of(String.valueOf(name)), found);
            return found.isEmpty() ? Response.missing("Datatable", name) : checked(String.valueOf(name));
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response checked(final String name) throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("x_registered_table_name", name);
        final long id = tables.insert("m_entity_datatable_check", row);
        record.insert(INSERT, Collections.singletonList(name), id);
        return Response.ok(id);
    }
}
