package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

public class Mappings {

    private final Helper helper;

    public Mappings(final Helper helper) {
        this.helper = helper;
    }

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        validateReasons(body);
    }

    private void validateReasons(final JsonObject body) {
        validate(body, "reasonMappings", helper::checkReasons);
    }

    private static void validate(final JsonElement body, final String name,
            final BiConsumer<List<String>, List<JsonObject>> more) {
        if (!exists(name, body)) {
            return;
        }
        final JsonArray items = arrayNamed(name, body);
        if (items == null || items.isEmpty()) {
            return;
        }
        final List<JsonObject> read = readItems(items);
        if (more != null) {
            more.accept(new ArrayList<>(), read);
        }
    }

    private static List<JsonObject> readItems(final JsonArray items) {
        final List<JsonObject> read = new ArrayList<>();
        int i = 0;
        do {
            final JsonObject item = items.get(i).getAsJsonObject();
            checkItem(item, "reasonId");
            checkItem(item, "accountId");
            final long reason = Long.parseLong(item.get("reasonId").getAsString());
            if (reason == Long.parseLong(item.get("accountId").getAsString())) {
                throw new IllegalArgumentException("reason.and.account.same");
            }
            read.add(item);
            i++;
        } while (i < items.size());
        return read;
    }

    private static void checkItem(final JsonObject item, final String name) {
        if (!item.has(name)) {
            throw new IllegalArgumentException(name + ".required");
        }
        if (item.get(name).getAsLong() <= 0) {
            throw new IllegalArgumentException(name + ".not.positive");
        }
    }

    private static boolean exists(final String name, final JsonElement element) {
        return element != null && element.getAsJsonObject().has(name);
    }

    private static JsonArray arrayNamed(final String name, final JsonElement element) {
        JsonArray array = null;
        if (element.isJsonObject() && element.getAsJsonObject().has(name)) {
            array = element.getAsJsonObject().get(name).getAsJsonArray();
        }
        return array;
    }

    public static final class Helper {

        private final Reasons reasons;

        public Helper(final Reasons reasons) {
            this.reasons = reasons;
        }

        void checkReasons(final List<String> errors, final List<JsonObject> mappings) {
            for (final JsonObject m : mappings) {
                if (reasons.find(m.get("reasonId").getAsLong()) == null) {
                    throw new IllegalArgumentException("reason.invalid");
                }
            }
        }
    }

    public interface Reasons {
        Object find(long id);
    }
}
