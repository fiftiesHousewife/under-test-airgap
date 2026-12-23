package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.math.BigDecimal;

public class FlagOrShare {

    public void create(final String text) {
        final JsonElement body = JsonParser.parseString(text);
        final Boolean enabled = booleanNamed("enabled", body);
        final BigDecimal share = decimalNamed("share", body);
        if (Boolean.TRUE.equals(enabled) || share != null) {
            throw new IllegalStateException("share.not.allowed");
        }
    }

    private static Boolean booleanNamed(final String name, final JsonElement element) {
        Boolean value = null;
        if (element.isJsonObject()) {
            final JsonObject object = element.getAsJsonObject();
            if (object.has(name) && object.get(name).isJsonPrimitive()) {
                value = object.get(name).getAsBoolean();
            }
        }
        return value;
    }

    private static BigDecimal decimalNamed(final String name, final JsonElement element) {
        final JsonObject object = element.getAsJsonObject();
        return object.has(name) ? object.get(name).getAsBigDecimal() : null;
    }
}
