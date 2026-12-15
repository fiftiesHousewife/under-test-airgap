package io.github.fiftieshousewife.airgap.localstart.starting;

import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;

/** How one start went: ready (and still running when stopped), its exit status if it ended, its last output. */
@Value
public class StartResult {
    boolean ready;
    @Getter(AccessLevel.PACKAGE) Integer exitStatus;
    List<String> lastOutput;
}
