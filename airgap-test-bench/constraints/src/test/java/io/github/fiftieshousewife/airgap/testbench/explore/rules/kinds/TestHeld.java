package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.List;
import lombok.Value;

@Value
class TestHeld implements Held {

    String path;
    List<String> values;

    @Override
    public int rank() {
        return 0;
    }
}
