package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.List;
import lombok.Value;

@Value
class TestHeld implements Held {

    String fieldPath;
    List<String> values;
    int ranked;

    TestHeld(final String path, final List<String> values) {
        this(path, values, 0);
    }

    TestHeld(final String path, final List<String> values, final int ranked) {
        this.fieldPath = path;
        this.values = values;
        this.ranked = ranked;
    }

    @Override
    public int firmness() {
        return ranked;
    }
}
