package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import com.google.gson.JsonElement;

public class ProductValidator {

    public static final String ADVANCED = "advanced-allocation";
    private final JsonHelper helper = new JsonHelper();

    public void validate(final String json) {
        final JsonElement element = helper.parse(json);
        final String strategy = helper.stringNamed("strategy", element);
        if (helper.parameterExists("fixedLength", element)) {
            final Integer fixedLength = helper.integerNamed("fixedLength", element);
            new Check().parameter("fixedLength").value(fixedLength).positive();
            if (!ADVANCED.equals(strategy)) {
                throw new IllegalStateException("fixed.length.only.advanced");
            }
        }
    }
}
