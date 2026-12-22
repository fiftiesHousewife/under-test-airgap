package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;

public class Variations {

    private static final List<String> SAVED = new ArrayList<>();

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (body.has("note")) {
            SAVED.add(body.get("note").getAsString());
        }
        if (Boolean.getBoolean("audited")) {
            SAVED.add("audit");
        }
        SAVED.add(body.get("name").getAsString());
    }
}
