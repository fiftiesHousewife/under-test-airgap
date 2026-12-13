package io.github.fiftieshousewife.airgap.localstart.explore.lending.hooks;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Hooks, as an application that binds the body to a class whose settings are a map: text there is a 400 that names no
// field, a body with no settings a 500 from the null map read, and settings without a key the hook needs a 400 for
// each, naming the key only among the error's arguments. The document gives the settings as a map of text
public final class Hooks {

    private static final String INSERT = "INSERT INTO m_hook (name, payload_url, content_type) VALUES (?, ?, ?)";
    private static final List<String> NEEDED = List.of("Payload URL", "Content Type");
    private final LendingTables tables;
    private final LendingRecord record;

    Hooks(final LendingTables tables, final LendingRecord record) {
        this.tables = tables;
        this.record = record;
    }

    public static Create of(final LendingTables tables, final LendingRecord record) {
        return new Hooks(tables, record)::create;
    }

    Response create(final Map<?, ?> body) throws IOException {
        final Object config = body.get("config");
        if (config != null && !(config instanceof Map)) {
            return Response.invalid(List.of(Map.of("parameterName", "id", "userMessageGlobalisationCode",
                    "error.msg.invalid.json.data", "developerMessage", "The referenced JSON data is invalid")));
        }
        final HookCreate request = new HookCreate(String.valueOf(body.get("name")), textsOf((Map<?, ?>) config));
        final Map<String, String> settings = assembled(request.getConfig());
        final List<Map<String, Object>> errors = new ArrayList<>();
        NEEDED.stream().filter(key -> !settings.containsKey(key)).forEach(key -> errors.add(notProvided(key)));
        return errors.isEmpty() ? made(request.getName(), settings) : Response.invalid(errors);
    }

    private static Map<String, String> textsOf(final Map<?, ?> config) {
        if (config == null) {
            return null;
        }
        final Map<String, String> texts = new LinkedHashMap<>();
        config.forEach((key, value) -> texts.put(String.valueOf(key), String.valueOf(value)));
        return texts;
    }

    private static Map<String, String> assembled(final Map<String, String> config) {
        final Map<String, String> settings = new LinkedHashMap<>();
        for (final Map.Entry<String, String> each : config.entrySet()) {
            settings.put(each.getKey(), each.getValue());
        }
        return settings;
    }

    private static Map<String, Object> notProvided(final String key) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("developerMessage", "Failed data validation due to: required.config.field.not.provided.");
        error.put("userMessageGlobalisationCode", "validation.msg.hook.required.config.field.not.provided");
        error.put("args", List.of(Map.of("value", key), Map.of("value", List.of())));
        return error;
    }

    private Response made(final String name, final Map<String, String> settings) throws IOException {
        final List<Object> values = List.of(name, settings.get(NEEDED.get(0)), settings.get(NEEDED.get(1)));
        try {
            final Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", values.get(0));
            row.put("payload_url", values.get(1));
            row.put("content_type", values.get(2));
            final long id = tables.insert("m_hook", row);
            record.insert(INSERT, values, id);
            return Response.ok(id);
        } catch (SQLException unmade) {
            throw new IOException(JsonWriting.of(values), unmade);
        }
    }
}
