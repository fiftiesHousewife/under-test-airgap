package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.text.NumberFormat;
import java.text.ParseException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class Ruled {

    public void create(final String text) throws ParseException {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final Integer id = integerOf(body, "accountingRule", Locale.getDefault());
        switch (Rule.fromInt(id)) {
            case NONE -> {}
            case CASH -> checkAccount(body);
            default -> throw new IllegalStateException("rule.unknown");
        }
    }

    private static void checkAccount(final JsonObject body) {
        checkMappings(body, Param.FUND_MAPPINGS.getValue());
    }

    private static void checkMappings(final JsonObject body, final String name) {
        if (!body.has(name)) {
            return;
        }
        final JsonArray items = body.getAsJsonArray(name);
        int i = 0;
        do {
            if (items.get(i).getAsJsonObject().has("reasonId")) {
                throw new IllegalArgumentException("account.not.found");
            }
            i++;
        } while (i < items.size());
    }

    private static Integer integerOf(final JsonObject body, final String name, final Locale locale)
            throws ParseException {
        return body.has(name)
                ? NumberFormat.getInstance(locale).parse(body.get(name).getAsString()).intValue()
                : null;
    }

    public enum Param {
        FUND_MAPPINGS("fundMappings");

        private final String value;

        Param(final String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    public enum Rule {
        NONE(1),
        CASH(2);

        private static final Map<Integer, Rule> BY_VALUE = new HashMap<>();

        static {
            for (final Rule r : values()) {
                BY_VALUE.put(r.value, r);
            }
        }

        final int value;

        Rule(final int value) {
            this.value = value;
        }

        public static Rule fromInt(final Integer value) {
            return BY_VALUE.get(value);
        }
    }
}
