package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ServerError;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// Client notes, as a JPA application saves an entity: the body validated first, then a new note must hold no id of
// its own, an error naming no field, as a JPA application's may; and it names its client as an object holding
// the client's id. The note is saved with no read first, its id taken from a sequence, so a client that doesn't exist
// breaks the foreign key as the row is inserted: the exception's message holds the INSERT, and the response is a 500
final class Notes {

    private static final String INSERT = "INSERT INTO m_client_note (note, client_id, id) VALUES (?, ?, ?)";
    private static final int PARENT_MISSING = 23_506;
    private final LendingTables tables;
    private final LendingRecord record;
    private long nextId = 50;

    Notes(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Long> client = clientId(body);
        final Optional<Response> wrong = wrong(body, client.isPresent());
        if (wrong.isPresent()) {
            return wrong.get();
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("note", String.valueOf(body.get("note")));
        row.put("client_id", client.get());
        row.put("id", ++nextId);
        return saved(row);
    }

    private static Optional<Response> wrong(final Map<?, ?> body, final boolean namesAClient) {
        if (body.get("note") == null) {
            return Optional.of(Response.mandatory("note"));
        }
        if (body.get("id") != null) {
            return Optional.of(Response.idExists());
        }
        return namesAClient ? Optional.empty() : Optional.of(Response.mandatory("client"));
    }

    private static Optional<Long> clientId(final Map<?, ?> body) {
        final Object client = body.get("client");
        return client instanceof Map ? BodyValues.wholeNumber((Map<?, ?>) client, "id") : Optional.empty();
    }

    private Response saved(final Map<String, Object> row) throws IOException {
        try {
            final long id = tables.insert("m_client_note", row);
            record.insert(INSERT, new ArrayList<>(row.values()), id);
            return Response.ok(id);
        } catch (SQLException rejected) {
            if (rejected.getErrorCode() != PARENT_MISSING) {
                throw new IOException(rejected);
            }
            record.failed(INSERT, new ArrayList<>(row.values()), PARENT_MISSING);
            throw new Response.Rejected(ServerError.response(), String.format(Locale.ROOT,
                    "could not execute statement [%s] [%s]", rejected.getMessage(), INSERT.toLowerCase(Locale.ROOT)),
                    rejected);
        }
    }
}
