package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class JsonBody {

    public void submit(final String text) {
        create(JsonParser.parseString(text).getAsJsonObject());
    }

    public void create(final JsonObject body) {
        if (!body.has("name")) {
            throw new IllegalArgumentException("name.required");
        }
        city(body.getAsJsonObject("address"));
        lines(body.getAsJsonArray("lines"));
    }

    private static void city(final JsonObject address) {
        if (address.get("city").getAsString().isEmpty()) {
            throw new IllegalArgumentException("city.blank");
        }
    }

    private static void lines(final JsonArray lines) {
        for (final JsonElement line : lines) {
            if (line.getAsJsonObject().get("amount").getAsInt() > 100) {
                throw new IllegalArgumentException("line.amount");
            }
        }
    }
}
