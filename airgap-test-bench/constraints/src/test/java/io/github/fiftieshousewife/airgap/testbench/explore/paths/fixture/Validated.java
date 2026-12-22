package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class Validated {

    public static final String ADVANCED = "advanced-allocation";
    private final Parser parser;

    public Validated() {
        this(new Strict());
    }

    public Validated(final Parser parser) {
        this.parser = parser;
    }

    public void create(final String text) {
        final JsonElement body = parser.parse(text);
        final Integer fixedLength = Helper.integerNamed("fixedLength", body);
        final String strategy = Helper.stringNamed("strategy", body);
        if (fixedLength != null) {
            new Check().parameter("fixedLength").value(fixedLength).positive();
            if (!ADVANCED.equals(strategy)) {
                throw new IllegalStateException("fixed.length.only.advanced");
            }
        }
    }

    public static final class Check {

        private String named;
        private Object given;

        public Check parameter(final String name) {
            this.named = name;
            return this;
        }

        public Check value(final Object v) {
            this.given = v;
            return this;
        }

        public void positive() {
            if (given != null && (Integer) given <= 0) {
                throw new IllegalArgumentException(named + ".not.positive");
            }
        }
    }

    public static final class Helper {

        private Helper() {
        }

        public static Integer integerNamed(final String name, final JsonElement from) {
            return has(name, from) ? Integer.valueOf(from.getAsJsonObject().get(name).getAsString()) : null;
        }

        public static String stringNamed(final String name, final JsonElement from) {
            return has(name, from) ? from.getAsJsonObject().get(name).getAsString() : null;
        }

        private static boolean has(final String name, final JsonElement from) {
            return from.isJsonObject() && from.getAsJsonObject().has(name);
        }
    }

    public interface Parser {

        JsonElement parse(String text);
    }

    public static final class Strict implements Parser {

        @Override
        public JsonElement parse(final String text) {
            return JsonParser.parseString(text);
        }
    }

    public static final class Lenient implements Parser {

        @Override
        public JsonElement parse(final String text) {
            return text.isEmpty() ? new JsonObject() : JsonParser.parseString(text);
        }
    }
}
