package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import java.util.Arrays;

public class Flags {

    private static final String VALID = "true,false";
    private final JsonHelper helper = new JsonHelper();

    public void create(final String json) {
        final String value = helper.stringNamed("flag", helper.parse(json));
        boolean invalid = true;
        for (final String input : Arrays.asList(VALID.split(","))) {
            if (input.equals(value.trim())) {
                invalid = false;
                break;
            }
        }
        if (invalid) {
            throw new IllegalArgumentException("flag.not.boolean");
        }
    }

    public void typed(final String json) {
        final Object value = helper.booleanNamed("flag", helper.parse(json));
        boolean invalid = true;
        for (final String input : Arrays.asList(VALID.split(","))) {
            if (input.equals(value.toString())) {
                invalid = false;
                break;
            }
        }
        if (invalid) {
            throw new IllegalArgumentException("flag.not.boolean");
        }
    }
}
