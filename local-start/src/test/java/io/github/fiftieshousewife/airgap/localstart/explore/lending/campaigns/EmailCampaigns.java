package io.github.fiftieshousewife.airgap.localstart.explore.lending.campaigns;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

// Email campaigns, whose code reads a locale its operation doesn't list and passes it to Objects.requireNonNull with
// its name, so a campaign sent without one meets a NullPointerException whose message is only "locale". The document
// gives locale an example in another operation
public final class EmailCampaigns {

    private static final String INSERT = "INSERT INTO m_email_campaign (campaign_name) VALUES (?)";
    private final LendingTables tables;
    private final LendingRecord record;

    EmailCampaigns(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new EmailCampaigns(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("campaignName") == null) {
            return Response.mandatory("campaignName");
        }
        Objects.requireNonNull(body.get("locale"), "locale");
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("campaign_name", String.valueOf(body.get("campaignName")));
        try {
            final long id = tables.insert("m_email_campaign", row);
            record.insert(INSERT, Collections.singletonList(row.get("campaign_name")), id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }
}
