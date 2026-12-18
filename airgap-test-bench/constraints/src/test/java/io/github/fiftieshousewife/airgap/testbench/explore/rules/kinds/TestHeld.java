package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import java.util.List;
import lombok.Value;

@Value
class TestHeld implements Held {

    FieldPath fieldPath;
    List<String> values;
    int ranked;

    TestHeld(final String path, final List<String> values) {
        this(path, values, 0);
    }

    TestHeld(final String path, final List<String> values, final int ranked) {
        this.fieldPath = FieldPath.of(path);
        this.values = values;
        this.ranked = ranked;
    }

    @Override
    public int firmness() {
        return ranked;
    }
}
