package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.List;

public class Nested {

    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        named(body);
        return Collections.singletonList(body);
    }

    private static void named(final JsonObject node) {
        if (!node.has("name")) {
            throw new IllegalArgumentException("name.required");
        }
        final JsonElement child = node.get("child");
        if (child != null) {
            childOf(child.getAsJsonObject());
        }
    }

    private static void childOf(final JsonObject child) {
        named(child);
    }
}
