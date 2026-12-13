package io.github.fiftieshousewife.airgap.localstart.explore.lending.savings;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// Savings accounts, made submitted, and moved through their states by a command on the account, named in the query,
// as the document lists them: approve a submitted one, undo the approval of an approved one, reject a submitted one,
// and activate an approved one. A command out of turn is a 403 that names no field
public final class SavingsAccounts {

    static final int SUBMITTED = 100;
    static final int ACTIVE = 300;
    private static final int APPROVED = 200;
    private static final int REJECTED = 500;
    private static final String INSERT = "INSERT INTO m_savings_account (external_id, status_enum) VALUES (?, ?)";
    private static final String SELECT = "SELECT * FROM m_savings_account WHERE id = ?";
    private static final String UPDATE = "UPDATE m_savings_account SET status_enum = ? WHERE id = ?";
    private static final Pattern COMMAND_IN_QUERY = Pattern.compile("^(?:.*&)?command=([^&]*).*$");
    private static final Pattern WHOLE = Pattern.compile("\\d+");
    private static final Map<String, List<Integer>> TURNS = Map.of("approve", List.of(SUBMITTED, APPROVED),
            "undoapproval", List.of(APPROVED, SUBMITTED), "reject", List.of(SUBMITTED, REJECTED),
            "activate", List.of(APPROVED, ACTIVE));
    private final LendingTables tables;
    private final LendingRecord record;

    public SavingsAccounts(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public Response create(final Map<?, ?> body) throws IOException {
        final Object external = body.get("externalId");
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("external_id", external == null ? null : String.valueOf(external));
        row.put("status_enum", SUBMITTED);
        try {
            final long id = tables.insert("m_savings_account", row);
            record.insert(INSERT, Arrays.asList(row.get("external_id"), SUBMITTED), id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    public Response command(final String account, final String query) throws IOException {
        final String command = query == null ? "" : COMMAND_IN_QUERY.matcher(query).replaceFirst("$1");
        final List<Integer> turn = TURNS.get(command);
        if (turn == null) {
            return Response.unsupportedValue("command", command);
        }
        return WHOLE.matcher(account).matches() ? moved(Long.parseLong(account), turn)
                : Response.missing("Savings account", account);
    }

    private Response moved(final long id, final List<Integer> turn) throws IOException {
        try {
            final List<Map<String, Object>> found = tables.query(SELECT, "m_savings_account", id);
            record.query(SELECT, List.of(id), found);
            if (found.isEmpty()) {
                return Response.missing("Savings account", id);
            }
            if (!turn.get(0).equals(found.get(0).get("m_savings_account.status_enum"))) {
                return Response.ruleBroken("The account is not in the state the command needs");
            }
            tables.set("m_savings_account", id, new AbstractMap.SimpleImmutableEntry<>("status_enum", turn.get(1)));
            record.update(UPDATE, List.of(turn.get(1), id), 1);
            return Response.ok(id);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }
}
