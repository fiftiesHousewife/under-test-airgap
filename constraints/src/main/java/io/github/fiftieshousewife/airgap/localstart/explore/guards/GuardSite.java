package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import lombok.Value;
import org.objectweb.asm.tree.MethodInsnNode;

// The call a check makes before a throw, and the result that passes it
@Value
class GuardSite {

    MethodInsnNode call;
    boolean passes;
}
