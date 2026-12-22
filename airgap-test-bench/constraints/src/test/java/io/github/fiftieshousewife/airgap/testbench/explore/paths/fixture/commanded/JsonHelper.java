package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

public class JsonHelper {

    public JsonElement parse(final String json) {
        JsonElement parsed = null;
        if (json != null && !json.isEmpty()) {
            parsed = JsonParser.parseString(json);
        }
        return parsed;
    }

    public boolean parameterExists(final String name, final JsonElement element) {
        return element != null && element.isJsonObject() && element.getAsJsonObject().has(name);
    }

    public Integer integerNamed(final String name, final JsonElement element) {
        return parameterExists(name, element)
                ? Integer.valueOf(element.getAsJsonObject().get(name).getAsString())
                : null;
    }

    public Boolean booleanNamed(final String name, final JsonElement element) {
        return parameterExists(name, element) ? element.getAsJsonObject().get(name).getAsBoolean() : null;
    }

    public String stringNamed(final String name, final JsonElement element) {
        return parameterExists(name, element) ? element.getAsJsonObject().get(name).getAsString() : null;
    }
}
