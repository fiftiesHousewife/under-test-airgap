package io.github.fiftieshousewife.airgap.localstart.explore.lending.products;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

// Delinquency ranges, as a lending application makes them: the body's locale must be a language, read as the
// application reads a locale, and its own schema gives it no example; the loans' schema gives the field of the same
// name one. An unknown language is named in the error's parameter, not the field, as the application writes it
public final class DelinquencyRanges {

    private static final String INSERT = "INSERT INTO m_delinquency_range (classification, min_age_days) VALUES (?, ?)";
    private static final Set<String> LANGUAGES = new TreeSet<>(Arrays.asList(Locale.getISOLanguages()));
    private final LendingTables tables;
    private final LendingRecord record;

    private DelinquencyRanges(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new DelinquencyRanges(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        if (body.get("classification") == null) {
            return Response.mandatory("classification");
        }
        final String locale = String.valueOf(body.get("locale"));
        if (!LANGUAGES.contains(locale.toLowerCase(Locale.ROOT).split("[-_]")[0])) {
            return invalidLanguage(locale);
        }
        try {
            final Map<String, Object> row = new LinkedHashMap<>();
            row.put("classification", String.valueOf(body.get("classification")));
            row.put("min_age_days", body.get("minimumAgeDays"));
            final long id = tables.insert("m_delinquency_range", row);
            record.insert(INSERT, Arrays.asList(row.get("classification"), row.get("min_age_days")), id);
            return Response.ok(id);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private static Response invalidLanguage(final String value) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("parameterName", value);
        error.put("developerMessage", String.format(Locale.ROOT,
                "The parameter `locale` has an invalid language value %s .", value));
        return Response.json(400, Collections.singletonMap("errors", Collections.singletonList(error)));
    }
}
