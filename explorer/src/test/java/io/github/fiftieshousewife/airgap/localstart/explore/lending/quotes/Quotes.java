package io.github.fiftieshousewife.airgap.localstart.explore.lending.quotes;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Quotes, as an application that binds two fields to the same enum: the role the payment is quoted for, and the role
// of the party that started it, whose first constant both share. A value that is none of the constants is a 500 from
// the enum's valueOf; the document lists the constants of each
public final class Quotes {

    private static final String INSERT = "INSERT INTO m_quote (transaction_role, initiator) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    enum Role { PAYER, PAYEE }

    Quotes(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Quotes(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Role role = roleOf(body.get("transactionRole"));
        final Object type = body.get("transactionType");
        final Role initiator = roleOf(type instanceof Map ? ((Map<?, ?>) type).get("initiator") : null);
        final List<Object> values = List.of(role.name(), initiator.name());
        try {
            final Map<String, Object> row = new LinkedHashMap<>();
            row.put("transaction_role", values.get(0));
            row.put("initiator", values.get(1));
            final long id = tables.insert("m_quote", row);
            record.insert(INSERT, values, id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    private static Role roleOf(final Object value) {
        return Role.valueOf(String.valueOf(value).toUpperCase(Locale.ROOT));
    }
}
