package io.github.fiftieshousewife.airgap.agent.start;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import java.security.ProtectionDomain;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.utility.JavaModule;

// The types the matcher takes whose class file their class loader holds: so a class made while the application runs,
// as a proxy or a subclass a framework writes, which reading the class files never meets, is left as it is
final class WithClassFiles implements AgentBuilder.RawMatcher {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private final ElementMatcher<TypeDescription> types;

    WithClassFiles(final ElementMatcher<TypeDescription> types) {
        this.types = types;
    }

    @Override
    public boolean matches(final TypeDescription type, final ClassLoader loader, final JavaModule module,
            final Class<?> redefined, final ProtectionDomain domain) {
        return types.matches(type) && loader != null && hasFile(loader, type.getInternalName() + ".class");
    }

    private static boolean hasFile(final ClassLoader loader, final String path) {
        OWN_WORK.starts();
        try {
            return loader.getResource(path) != null;
        } finally {
            OWN_WORK.ends();
        }
    }
}
