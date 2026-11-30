package io.github.fiftieshousewife.airgap.gradle.localstart;

import java.util.List;
import lombok.Value;

/** How one start went: ready (and still running when stopped), its exit status if it ended, its last output. */
@Value
public class StartResult {
    boolean ready;
    Integer exitStatus;
    List<String> lastOutput;
}
