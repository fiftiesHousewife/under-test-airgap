package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.math.BigDecimal;

public class Ordered {

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (body.get("a").getAsInt() == 1) {
            throw new IllegalArgumentException("a.one");
        }
        if (body.get("b").getAsInt() == 0) {
            throw new IllegalArgumentException("b.zero");
        }
        later(body);
    }

    private static void later(final JsonObject body) {
        if (body.get("b").getAsInt() == 1 && body.get("c").getAsInt() == 0) {
            throw new IllegalArgumentException("c.zero");
        }
    }

    public static class PassedOn {
        public void create(final String text) {
            final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
            final BigDecimal principal = amountOf(body.get("principal"));
            if (body.has("fee")) {
                amountOf(body.get("fee"));
            }
            amountOf(JsonParser.parseString("1"));
            if (principal.signum() < 0) {
                throw new IllegalArgumentException("principal.negative");
            }
        }

        private static BigDecimal amountOf(final JsonElement value) {
            return value.getAsBigDecimal();
        }
    }
}
