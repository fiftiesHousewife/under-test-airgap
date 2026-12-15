package io.github.fiftieshousewife.airgap.localstart.explore.lending.savings;

import com.sun.net.httpserver.HttpExchange;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.PathParam;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.QueryParam;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ThrownRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.AbstractMap;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// Savings accounts, made submitted, and moved through their states by a command on the account, named in the query,
// which the document lists no values of: reject a submitted one, which no command moves on from, approve a submitted
// one, undo the approval of an approved one, and activate an approved one. The command is bound as a JAX-RS resource
// binds it and compared with each in a private method, which throws for one it doesn't know, recorded as the agent
// records an exception. A command out of turn is a 403 that names no field. Approval and activation each need their
// date, read with the body's dateFormat and locale, else a 400 naming it
@SuppressFBWarnings(value = {"EI_EXPOSE_REP2", "IMPROPER_UNICODE"}, justification = "The API's own tables and record,"
        + " shared on purpose; commands matched in any case, as the application matches them")
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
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
    private static final Map<String, String> DATED = Map.of("approve", "approvedOnDate", "activate",
            "activatedOnDate");
    private static final List<List<Integer>> TURNS = List.of(List.of(SUBMITTED, REJECTED),
            List.of(SUBMITTED, APPROVED), List.of(APPROVED, SUBMITTED), List.of(APPROVED, ACTIVE));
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
        } catch (SQLException duplicate) {
            record.failed(INSERT, Arrays.asList(row.get("external_id"), SUBMITTED), duplicate.getErrorCode());
            return Response.ruleBroken("Savings account with externalId " + external + " already exists");
        }
    }

    public Response command(final String account, final HttpExchange exchange, final ThrownRecord thrown)
            throws IOException {
        final String query = exchange.getRequestURI().getQuery();
        final String command = query == null ? "" : COMMAND_IN_QUERY.matcher(query).replaceFirst("$1");
        final String dated = DATED.get(command.toLowerCase(Locale.ROOT));
        if (dated != null && !isDate(BodyValues.of(exchange), dated)) {
            return Response.mandatory(dated);
        }
        try {
            return transition(account, command);
        } catch (Response.Rejected rejected) {
            thrown.write(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER), rejected);
            return rejected.response();
        }
    }

    public Response transition(@PathParam("accountId") final String account,
            @QueryParam("command") final String command) throws IOException {
        final List<Integer> turn = turnOf(command);
        return WHOLE.matcher(account).matches() ? moved(Long.parseLong(account), turn)
                : Response.missing("Savings account", account);
    }

    // The command's turn: the state it moves an account from and the one it moves it to
    private static List<Integer> turnOf(final String command) {
        final boolean[] named = {is(command, "reject"), is(command, "approve"), is(command, "undoapproval"),
            is(command, "activate")};
        for (int at = 0; at < named.length; at++) {
            if (named[at]) {
                return TURNS.get(at);
            }
        }
        throw new Response.Rejected(Response.unsupportedValue("command", command), "Unrecognized command", null);
    }

    private static boolean isDate(final Map<?, ?> body, final String field) {
        try {
            DateTimeFormatter.ofPattern(String.valueOf(body.get("dateFormat")),
                    Locale.forLanguageTag(String.valueOf(body.get("locale")))).parse(String.valueOf(body.get(field)));
            return true;
        } catch (DateTimeParseException | IllegalArgumentException unread) {
            return false;
        }
    }

    private static boolean is(final String command, final String expected) {
        return command != null && command.trim().equalsIgnoreCase(expected);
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
