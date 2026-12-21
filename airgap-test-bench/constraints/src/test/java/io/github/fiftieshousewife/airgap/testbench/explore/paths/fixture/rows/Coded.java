package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Coded {

    @SuppressWarnings("PMD.CyclomaticComplexity") // a check by a code table, an enum's name and a library's method
    public List<Object> create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (Rule.fromInt(body.get("rule").getAsInt()) == null) {
            throw new IllegalArgumentException("rule.unknown");
        }
        if ("CASH".equals(Rule.fromInt(body.get("basis").getAsInt()).name())) {
            throw new IllegalArgumentException("basis.not.cash");
        }
        if (inherited() > body.get("count").getAsInt()) {
            throw new IllegalArgumentException("count.negative");
        }
        return Collections.singletonList(body);
    }

    private static int inherited() {
        return new ArrayList<String>() { }.size();
    }

    public enum Rule {
        NONE(1), CASH(2), ACCRUAL(3);

        private static final Map<Integer, Rule> BY_CODE = new HashMap<>();
        private final int code;

        static {
            for (final Rule r : values()) {
                BY_CODE.put(r.code, r);
            }
        }

        Rule(final int code) {
            this.code = code;
        }

        public static Rule fromInt(final int code) {
            return BY_CODE.get(code);
        }
    }
}
