package example.airgap.routes;

import io.github.fiftieshousewife.airgap.agent.hooks.Hook;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.description.type.TypeDescription;

// The JDK methods the agent's hooks rewrite, as owner.name(descriptor), found on the running JDK.
final class HookedMethods {

    private HookedMethods() {
    }

    // The methods the agent's refusing hooks rewrite, worked out from the hooks themselves, as the self-check does.
    // Hooks that only hand a test over to other threads guard nothing, and a hook the agent leaves out on this JDK
    // isn't there, so a route through them goes on.
    static Set<String> find() {
        final Set<String> methods = new HashSet<>();
        for (final Hook hook : Hook.values()) {
            if (hook.refuses() && hook.appliesHere()) {
                methods.addAll(methodsOf(hook));
            }
        }
        return methods;
    }

    // The methods one hook rewrites on this JDK; none if its class isn't on it
    private static List<String> methodsOf(final Hook hook) {
        final TypeDescription type;
        try {
            type = TypeDescription.ForLoadedType.of(Class.forName(hook.getTypeName(), false, null));
        } catch (ClassNotFoundException notOnThisJdk) {
            return Collections.emptyList();
        }
        final List<String> methods = new ArrayList<>();
        for (final MethodDescription method : type.getDeclaredMethods().filter(hook.getMethods())) {
            methods.add(type.getInternalName() + "." + method.getInternalName() + method.getDescriptor());
        }
        return methods;
    }
}
