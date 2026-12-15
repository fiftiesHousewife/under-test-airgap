package io.github.fiftieshousewife.airgap.agent.start;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.dynamic.DynamicType;

// The transformer every hook installs: each visitor applied to the type, whatever class loader, module or protection
// domain it comes with
final class Visits {

    private Visits() {
    }

    static AgentBuilder.Transformer of(final AsmVisitorWrapper... visitors) {
        return (type, ignoredDescription, ignoredLoader, ignoredModule, ignoredDomain) -> {
            DynamicType.Builder<?> visited = type;
            for (final AsmVisitorWrapper each : visitors) {
                visited = visited.visit(each);
            }
            return visited;
        };
    }
}
