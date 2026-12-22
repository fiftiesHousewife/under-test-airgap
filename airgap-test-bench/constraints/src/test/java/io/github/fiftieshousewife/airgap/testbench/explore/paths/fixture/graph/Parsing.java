package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class Parsing {

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (longNamed("count", body) > 10) {
            throw new IllegalArgumentException("count.large");
        }
    }

    static long longNamed(final String name, final JsonObject from) {
        final String value = from.get(name).getAsString();
        return Long.parseLong(value);
    }
}
