package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class DaysOfMonth {

    private static final Integer SEMI_MONTHLY = 6;

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (!body.has("first") && body.has("second")) {
            throw new IllegalArgumentException("first.required.with.second");
        }
        checkFrequency(body);
    }

    private static void checkFrequency(final JsonObject body) {
        final Integer frequency = body.get("frequency").getAsInt();
        if (body.has("first") && !SEMI_MONTHLY.equals(frequency)) {
            throw new IllegalArgumentException("days.only.for.semi.monthly");
        }
        checkTerm(body, frequency);
    }

    private static void checkTerm(final JsonObject body, final int frequency) {
        if (frequency != body.get("term").getAsInt()) {
            throw new IllegalArgumentException("term.not.the.same.as.frequency");
        }
    }
}
