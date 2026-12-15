package io.github.fiftieshousewife.airgap.localstart.explore.lending.campaigns;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

// Email campaigns, whose code reads a locale its operation doesn't list through a helper and passes it to the JDK's
// DateTimeFormatter#withLocale, which checks its own parameter, also named locale: a campaign sent without one meets a
// NullPointerException whose message is only "locale", on a line that holds no such text. The document gives locale
// an example in another operation
public final class EmailCampaigns {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.ROOT);
    private static final LocalDate SUBMITTED = LocalDate.of(2026, 12, 15);
    private static final String INSERT = "INSERT INTO m_email_campaign (campaign_name, submitted_on) VALUES (?, ?)";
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
        final Locale locale = localeOf(body);
        final DateTimeFormatter format = FORMAT.withLocale(locale);
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("campaign_name", String.valueOf(body.get("campaignName")));
        row.put("submitted_on", SUBMITTED.format(format));
        try {
            final long id = tables.insert("m_email_campaign", row);
            record.insert(INSERT, new ArrayList<>(row.values()), id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
    }

    private static Locale localeOf(final Map<?, ?> body) {
        final Object tag = body.get("locale");
        return tag == null ? null : Locale.forLanguageTag(String.valueOf(tag));
    }
}
