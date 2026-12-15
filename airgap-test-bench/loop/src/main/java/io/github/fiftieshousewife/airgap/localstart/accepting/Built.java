package io.github.fiftieshousewife.airgap.localstart.accepting;

import java.io.File;
import lombok.Value;

// What a run built for one system, where the loop wrote it, and where a project keeps it.
@Value
class Built {
    String what;
    String system;
    File made;
    File kept;
}
