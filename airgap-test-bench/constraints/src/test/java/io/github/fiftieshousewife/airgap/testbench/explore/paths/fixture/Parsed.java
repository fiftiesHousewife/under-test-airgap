package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class Parsed {

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (toWhole(body.get("period").getAsString()) == 7) {
            throw new IllegalArgumentException("period.seven");
        }
        if (body.get("name").getAsString().isEmpty()) {
            throw new IllegalArgumentException("name.blank");
        }
    }

    private static int toWhole(final String text) {
        return Integer.parseInt(text.trim());
    }
}
