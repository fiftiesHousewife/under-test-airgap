package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ServerError;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// Templates, as an application whose request object's values reach code that reads them unchecked: the type is found
// among its enum's constants by a stream comparing each one's id with it, and the entity is the constant of its enum
// at its place, so either left out is a 500 from the null unboxed; a type not among them is a 404 thrown from the
// lookup, an entity past the last constant a 500, and text where a number goes a 400. The document lists neither, so
// only the code holds the values
final class Templates {

    private static final String INSERT = "INSERT INTO m_template (name, text, type, entity) VALUES (?, ?, ?, ?)";
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.0+)?");
    private static final int NOT_NULL = 23_502;
    private final LendingTables tables;
    private final LendingRecord record;

    Templates(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Optional<Response> notANumber = notANumber(body, "type").map(Optional::of)
                .orElseGet(() -> notANumber(body, "entity"));
        if (notANumber.isPresent()) {
            return notANumber.get();
        }
        final Integer type = integerOf(body.get("type"));
        final TemplateType found = typeOf(type);
        final TemplateEntity entity = TemplateEntity.values()[integerOf(body.get("entity")).intValue()];
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("name", body.get("name"));
        row.put("text", body.get("text"));
        row.put("type", found.getId());
        row.put("entity", entity.getLabel());
        return saved(row);
    }

    private static TemplateType typeOf(final Integer type) {
        return Arrays.stream(TemplateType.values()).filter(each -> each.getId() == type).findFirst()
                .orElseThrow(() -> new Response.Rejected(Response.missing("Template with type", type),
                        String.format(Locale.ROOT, "Template with type with identifier %s does not exist", type),
                        null));
    }

    private static Integer integerOf(final Object value) {
        return value == null ? null : Integer.valueOf(new BigDecimal(String.valueOf(value)).intValueExact());
    }

    private static Optional<Response> notANumber(final Map<?, ?> body, final String field) {
        final Object value = body.get(field);
        return value == null || NUMBER.matcher(String.valueOf(value)).matches() ? Optional.empty()
                : Optional.of(Response.notANumber(field, String.valueOf(value)));
    }

    private Response saved(final Map<String, Object> row) throws IOException {
        try {
            final long id = tables.insert("m_template", row);
            record.insert(INSERT, new ArrayList<>(row.values()), id);
            return Response.ok(id);
        } catch (SQLException rejected) {
            if (rejected.getErrorCode() != NOT_NULL) {
                throw new IOException(rejected);
            }
            record.failed(INSERT, new ArrayList<>(row.values()), NOT_NULL);
            throw new Response.Rejected(ServerError.response(), String.format(Locale.ROOT,
                    "could not execute statement [%s]", rejected.getMessage()), rejected);
        }
    }
}
