package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.servers.Login;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Client visits, recorded at the office of the user the request is logged in as: the user is read from the users'
// table by the name the login's token gives, joined to the user's office, as an application checking its user's
// own rights does. A user with no row there has no office, and the response is a 403
final class Visits {

    private static final String OFFICE = "SELECT u.office_id FROM m_appuser u JOIN m_office o ON o.id = u.office_id"
            + " WHERE u.username = ?";
    private static final String INSERT = "INSERT INTO m_client_visit (note, office_id) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    Visits(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("note") == null) {
            return Response.mandatory("note");
        }
        try {
            final List<Map<String, Object>> offices = tables.query(OFFICE, "m_appuser", Login.SUBJECT);
            record.query(OFFICE, Collections.singletonList(Login.SUBJECT), offices);
            if (offices.isEmpty()) {
                return Response.noOffice();
            }
            final Map<String, Object> row = new LinkedHashMap<>();
            row.put("note", String.valueOf(body.get("note")));
            row.put("office_id", offices.get(0).get("m_appuser.office_id"));
            final long id = tables.insert("m_client_visit", row);
            record.insert(INSERT, Arrays.asList(row.get("note"), row.get("office_id")), id);
            return Response.ok(id);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }
}
