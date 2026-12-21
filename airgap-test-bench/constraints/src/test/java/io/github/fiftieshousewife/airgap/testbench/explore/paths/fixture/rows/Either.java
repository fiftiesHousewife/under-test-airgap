package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.List;

public class Either {

    private final Check check;

    public Either(final Check check) {
        this.check = check;
    }

    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        check.check(body);
        return Collections.singletonList(body);
    }

    static void invalid() {
        throw new IllegalArgumentException("invalid");
    }

    public interface Check {
        void check(JsonObject body);
    }

    public static final class ByName implements Check {
        @Override
        public void check(final JsonObject body) {
            if (!body.has("name")) {
                invalid();
            }
        }
    }

    public static final class ByOwner implements Check {
        @Override
        public void check(final JsonObject body) {
            if (!body.has("owner")) {
                invalid();
            }
        }
    }
}
