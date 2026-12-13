package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Provisioning criteria, each with a definition whose percentage the database keeps in a column of five digits, two
// after the point: a percentage too large for it is a 403 holding the database's own message, as an application
// that reports a data integrity issue with its cause does. The percentage is bound as a decimal of two places, as
// such an application binds it. The document gives the percentage no example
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
        row.put("provision_percentage", new BigDecimal(String.valueOf(percentage)).setScale(2, RoundingMode.HALF_UP));
        try {
            final long id = tables.insert("m_provisioning_criteria_definition", row);
            record.insert(INSERT, Arrays.asList(row.get("criteria_name"), row.get("provision_percentage")), id);
            return Response.ok(id);
        } catch (SQLException tooLong) {
            return Response.dataIntegrity(tooLong.getMessage());
        }
    }

    private static Object percentageOf(final Object definitions) {
        return definitions instanceof List && !((List<?>) definitions).isEmpty()
                ? ((Map<?, ?>) ((List<?>) definitions).get(0)).get("provisioningPercentage") : null;
    }
}
