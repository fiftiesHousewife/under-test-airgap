package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// An invitation accepted by the code it was sent with: the invitation is found by its code, a column no foreign key
// refers to, as an application finds a password reset by its key. No invitation holding the code is a 400 saying
// none was found
final class Invitations {

    private static final String BY_CODE = "SELECT id FROM m_client_invitation WHERE code = ?";
    private static final String INSERT = "INSERT INTO m_invitation_acceptance (invitation_id) VALUES (?)";
    private final LendingTables tables;
    private final LendingRecord record;

    Invitations(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Response accept(final Map<?, ?> body) throws IOException {
        final Object sent = body.get("code");
        if (sent == null) {
            return Response.mandatory("code");
        }
        try {
            return accepted(String.valueOf(sent));
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Response accepted(final String code) throws SQLException, IOException {
        final List<Map<String, Object>> found = tables.query(BY_CODE, "m_client_invitation", code);
        record.query(BY_CODE, Collections.singletonList(code), found);
        if (found.isEmpty()) {
            return Response.noneFound("No invitation was found for this code");
        }
        final Object invitation = found.get(0).get("m_client_invitation.id");
        final long id = tables.insert("m_invitation_acceptance", Collections.singletonMap("invitation_id",
                invitation));
        record.insert(INSERT, Collections.singletonList(invitation), id);
        return Response.ok(id);
    }
}
