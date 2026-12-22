package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.text.ParseException;
import java.util.Locale;

public class Parsing {

    public void create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        if (longNamed("count", body) > 10) {
            throw new IllegalArgumentException("count.large");
        }
        if (decimalNamed("amount", body).signum() < 0) {
            throw new IllegalArgumentException("amount.negative");
        }
    }

    static long longNamed(final String name, final JsonObject from) {
        final String value = from.get(name).getAsString();
        return Long.parseLong(value);
    }

    static BigDecimal decimalNamed(final String name, final JsonObject from) {
        final String value = from.get(name).getAsString();
        try {
            final DecimalFormat format = (DecimalFormat) NumberFormat.getInstance(Locale.ROOT);
            format.setParseBigDecimal(true);
            return (BigDecimal) format.parse(value);
        } catch (final ParseException e) {
            throw new IllegalStateException("amount.invalid", e);
        }
    }
}
