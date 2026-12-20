package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import java.util.Locale;
import lombok.Value;
import org.objectweb.asm.tree.MethodNode;

// A method called, by its class, name and descriptor
@Value
class Called {

    String owner;
    String name;
    String descriptor;

    Called on(final String type) {
        return new Called(type, name, descriptor);
    }

    boolean isOf(final MethodNode method) {
        return name.equals(method.name) && descriptor.equals(method.desc);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s.%s%s", owner, name, descriptor);
    }
}
