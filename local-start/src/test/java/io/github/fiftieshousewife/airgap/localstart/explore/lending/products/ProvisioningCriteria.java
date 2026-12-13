package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Provisioning criteria, each with a definition whose percentage the database keeps in a column of five digits, two
// after the point: a percentage too large for it is a 403 with a plain message, as an application that reports a
// data integrity issue without its cause does, and the failed INSERT is in the SQL record. The percentage is bound
// as the number the body sent. The document gives the percentage no example
public final class ProvisioningCriteria {

    private static final String INSERT = "INSERT INTO m_provisioning_criteria_definition (criteria_name,"
            + " provision_percentage) VALUES (?, ?)";
    private final LendingTables tables;
    private final LendingRecord record;

    ProvisioningCriteria(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new ProvisioningCriteria(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("criteriaName") == null) {
            return Response.mandatory("criteriaName");
        }
        final Object percentage = percentageOf(body.get("definitions"));
        if (percentage == null) {
            return Response.mandatory("definitions[0].provisioningPercentage");
        }
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("criteria_name", String.valueOf(body.get("criteriaName")));
        row.put("provision_percentage", new BigDecimal(new BigDecimal(String.valueOf(percentage))
                .stripTrailingZeros().toPlainString()));
        return made(row);
    }

    // The row inserted, or the failed INSERT recorded with the database's code and a 403 with the plain message
    private Response made(final Map<String, Object> row) throws IOException {
        final List<Object> values = Arrays.asList(row.get("criteria_name"), row.get("provision_percentage"));
        try {
            final long id = tables.insert("m_provisioning_criteria_definition", row);
            record.insert(INSERT, values, id);
            return Response.ok(id);
        } catch (SQLException tooLong) {
            record.failed(INSERT, values, tooLong.getErrorCode());
            return Response.dataIntegrity(null);
        }
    }

    private static Object percentageOf(final Object definitions) {
        return definitions instanceof List && !((List<?>) definitions).isEmpty()
                ? ((Map<?, ?>) ((List<?>) definitions).get(0)).get("provisioningPercentage") : null;
    }
}
