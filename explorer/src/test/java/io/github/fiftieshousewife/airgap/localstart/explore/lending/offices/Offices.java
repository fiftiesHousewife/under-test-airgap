package io.github.fiftieshousewife.airgap.localstart.explore.lending.offices;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

// Offices, each a branch under a parent office it looks up: the new office's hierarchy is its parent's with the
// parent's id after it, and a parent whose hierarchy doesn't start with a dot, as a row the application didn't make,
// is one the user may not act on, a 403 as the user's other denials are
public final class Offices {

    private static final String PARENT = "SELECT * FROM m_office WHERE id = ?";
    private static final String INSERT = "INSERT INTO m_office (name, parent_id, hierarchy, branch)"
            + " VALUES (?, ?, ?, TRUE)";
    private static final Map<String, String> NOT_ALLOWED = Map.of("developerMessage",
            "The user does not have sufficient privileges to perform this action.", "httpStatusCode", "403");
    private final LendingTables tables;
    private final LendingRecord record;

    Offices(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Offices(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<String> mandatory = Stream.of("name", "parentId").filter(name -> body.get(name) == null)
                .findFirst();
        if (mandatory.isPresent()) {
            return Response.mandatory(mandatory.get());
        }
        try {
            return under(idOf(body.get("parentId")), String.valueOf(body.get("name")));
        } catch (NumberFormatException notANumber) {
            return Response.notANumber("parentId", String.valueOf(body.get("parentId")));
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    // The office made under its parent, if the parent is found and the user may act on it
    private Response under(final long parent, final String name) throws SQLException, IOException {
        final List<Map<String, Object>> found = tables.query(PARENT, "m_office", parent);
        record.query(PARENT, List.of(String.valueOf(parent)), found);
        if (found.isEmpty()) {
            return Response.missing("Office", parent);
        }
        final String hierarchy = String.valueOf(found.get(0).get("m_office.hierarchy"));
        return hierarchy.startsWith(".") ? made(name, parent, hierarchy + parent + ".")
                : Response.json(403, NOT_ALLOWED);
    }

    private Response made(final String name, final long parent, final String hierarchy)
            throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", name);
        row.put("parent_id", parent);
        row.put("hierarchy", hierarchy);
        row.put("branch", true);
        final long id = tables.insert("m_office", row);
        record.insert(INSERT, Arrays.asList(name, parent, hierarchy), id);
        return Response.ok(id);
    }

    private static long idOf(final Object given) {
        return given instanceof Number ? ((Number) given).longValue() : Long.parseLong(String.valueOf(given));
    }
}
