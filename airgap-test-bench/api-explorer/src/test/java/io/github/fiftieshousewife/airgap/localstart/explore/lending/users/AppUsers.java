package io.github.fiftieshousewife.airgap.localstart.explore.lending.users;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.net.ConnectException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

// Users, as an application that mails a new user their password when the body asks it to. The document leaves the
// choice out: a body without it is a 500 from the flag read as a Boolean; a body asking for the mail is a 400 naming
// the address, as the mail server can't be reached, with the failed connection among the exception's causes
public final class AppUsers {

    private static final String INSERT = "INSERT INTO m_portal_user (username, email) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    AppUsers(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new AppUsers(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final boolean mailed = (Boolean) body.get("sendPasswordToEmail");
        final Object email = body.get("email");
        if (mailed) {
            throw new Response.Rejected(Response.mailFailed(String.valueOf(email)), new IllegalStateException(
                    "Mail server connection failed", new ConnectException("Connection refused")));
        }
        try {
            return made(body.get("username"), email);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    private Response made(final Object username, final Object email) throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("username", username);
        row.put("email", email);
        final long id = tables.insert("m_portal_user", row);
        record.insert(INSERT, Arrays.asList(username, email), id);
        return Response.ok(id);
    }
}
