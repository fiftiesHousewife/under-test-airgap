package io.github.fiftieshousewife.airgap.localstart.explore.lending.offices;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

// Centers, as an application that reads its body with Jackson into a class whose groupMembers is a set of longs: a
// single value is taken as the set's one item, an item that isn't a number makes the body invalid JSON, a 400 whose
// exception names the item's path, and each group must exist
public final class Centers {

    private static final String GROUP = "SELECT * FROM m_group WHERE id = ?";
    private static final String INSERT = "INSERT INTO m_group (office_id, name) VALUES (?, ?)";
    private static final String INVALID = "The JSON provided in the body of the request is invalid or missing.";
    private final LendingTables tables;
    private final LendingRecord record;

    Centers(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Centers(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final List<Long> members = membersOf(body.get("groupMembers"));
        final Optional<String> mandatory = Stream.of("name", "officeId").filter(name -> body.get(name) == null)
                .findFirst();
        if (mandatory.isPresent()) {
            return Response.mandatory(mandatory.get());
        }
        try {
            final Optional<Long> missing = firstMissing(members);
            return missing.isPresent() ? Response.missing("Group", missing.get())
                    : made(numberAt(body.get("officeId"), 0), String.valueOf(body.get("name")));
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private Optional<Long> firstMissing(final List<Long> members) throws SQLException, IOException {
        for (final Long member : members) {
            final List<Map<String, Object>> group = tables.query(GROUP, "m_group", member);
            record.query(GROUP, List.of(String.valueOf(member)), group);
            if (group.isEmpty()) {
                return Optional.of(member);
            }
        }
        return Optional.empty();
    }

    private static List<Long> membersOf(final Object value) {
        final Collection<?> items = value == null ? Collections.emptyList()
                : value instanceof Collection ? (Collection<?>) value : Collections.singletonList(value);
        final List<Long> members = new ArrayList<>();
        int at = 0;
        for (final Object item : items) {
            members.add(numberAt(item, at++));
        }
        return members;
    }

    private static Long numberAt(final Object item, final int at) {
        if (item instanceof Number) {
            return ((Number) item).longValue();
        }
        try {
            return Long.valueOf(String.valueOf(item));
        } catch (NumberFormatException notANumber) {
            throw new Response.Rejected(Response.noneFound(INVALID), String.format(Locale.ROOT, "Cannot deserialize"
                    + " value of type `java.lang.Long` from String \"%s\": not a valid `java.lang.Long` value (through"
                    + " reference chain: CenterCreateRequest[\"groupMembers\"]->java.util.HashSet[%d])", item, at),
                    notANumber);
        }
    }

    private Response made(final Long office, final String name) throws SQLException, IOException {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("office_id", office);
        row.put("name", name);
        final long id = tables.insert("m_group", row);
        record.insert(INSERT, List.of(office, name), id);
        return Response.ok(id);
    }
}
