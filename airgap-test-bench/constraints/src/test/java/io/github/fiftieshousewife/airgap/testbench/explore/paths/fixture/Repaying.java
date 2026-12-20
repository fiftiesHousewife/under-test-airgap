package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class Repaying {

    private static final Integer SEMI_MONTHLY = 6;

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (!body.has("dayOfMonth")) {
            throw new IllegalArgumentException("dayOfMonth.required");
        }
        final Integer frequency = body.get("frequency").getAsInt();
        if (!SEMI_MONTHLY.equals(frequency)) {
            throw new IllegalArgumentException("dayOfMonth.only.for.semi.monthly");
        }
    }
}
