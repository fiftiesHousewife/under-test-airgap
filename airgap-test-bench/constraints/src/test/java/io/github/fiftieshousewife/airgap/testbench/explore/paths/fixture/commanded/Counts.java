package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import java.text.NumberFormat;
import java.text.ParseException;
import java.util.Locale;

public class Counts {

    private final JsonHelper helper = new JsonHelper();

    public void create(final String json) {
        final Number parsed = parsed(helper.stringNamed("count", helper.parse(json)));
        final double asDouble = parsed.doubleValue();
        final int asInt = parsed.intValue();
        if (!Double.valueOf(asDouble).equals(Double.valueOf(Integer.valueOf(asInt)))) {
            throw new IllegalArgumentException("count.not.whole");
        }
    }

    private static Number parsed(final String text) {
        try {
            return NumberFormat.getInstance(Locale.ROOT).parse(text);
        } catch (ParseException e) {
            throw new IllegalArgumentException("count.not.number", e);
        }
    }
}
