package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class Supported {

    private static final Set<String> SUPPORTED = new HashSet<>(Arrays.asList("name", "amount"));

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        for (final String key : body.keySet()) {
            if (!SUPPORTED.contains(key)) {
                throw new IllegalArgumentException("parameter.unsupported");
            }
        }
    }
}
