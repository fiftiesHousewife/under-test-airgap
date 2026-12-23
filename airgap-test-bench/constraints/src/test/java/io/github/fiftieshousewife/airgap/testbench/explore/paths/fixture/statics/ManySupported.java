package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class ManySupported {

    public static final Set<String> SUPPORTED = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "field00", "field01", "field02", "field03", "field04", "field05", "field06", "field07", "field08",
            "field09", "field10", "field11", "field12", "field13", "field14", "field15", "field16", "field17",
            "field18", "field19", "field20", "field21", "field22", "field23", "field24", "field25", "field26",
            "field27", "field28", "field29", "field30", "field31", "field32", "field33", "field34", "field35",
            "field36", "field37", "field38", "field39")));

    public boolean supports(final String name) {
        return SUPPORTED.contains(name);
    }
}
