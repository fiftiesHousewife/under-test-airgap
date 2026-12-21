package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.List;

public class SharedCheck {

    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        required(body, "name");
        required(body, "owner");
        required(body, "name");
        return Collections.singletonList(body);
    }

    private static void required(final JsonObject body, final String field) {
        if (!body.has(field)) {
            throw new IllegalArgumentException(field + ".required");
        }
    }
}
