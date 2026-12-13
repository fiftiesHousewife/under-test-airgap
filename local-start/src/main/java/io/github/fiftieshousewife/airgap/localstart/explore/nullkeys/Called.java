package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.Locale;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// What a called method shows of the names a request's values are read by, from its class file: the property a getter
// reads, where its class declares a field of that name, as a request's body bound to an object is read; and the names
// the value it returns was read by, for a call passed none, as a helper that reads the locale is passed only the body,
// a few calls deep, as a helper may hand the call to another
final class Called {

    private static final int MOST_CALLS = 3;

    private final ClassFiles classFiles;
    private final int depth;

    Called(final ClassFiles classFiles, final int depth) {
        this.classFiles = classFiles;
        this.depth = depth;
    }

    static Called none() {
        return new Called(null, MOST_CALLS);
    }

    String returned(final MethodInsnNode call) {
        if (classFiles == null || depth >= MOST_CALLS) {
            return "";
        }
        return classFiles.named(call.owner).flatMap(node -> node.methods.stream()
                .filter(method -> isCalled(method, call)).findFirst()
                .map(method -> new ValueSources(node.name, method, new Called(classFiles, depth + 1))
                        .returnedPath())).orElse("");
    }

    Optional<String> property(final MethodInsnNode call) {
        final Optional<String> named = call.getOpcode() == Opcodes.INVOKESTATIC || classFiles == null
                || !call.desc.startsWith("()") || Type.getReturnType(call.desc).getSort() == Type.VOID
                ? Optional.empty() : gotten(call.name);
        return named.filter(property -> classFiles.named(call.owner)
                .filter(node -> node.fields.stream().anyMatch(field -> field.name.equals(property))).isPresent());
    }

    private static Optional<String> gotten(final String method) {
        final int start = method.startsWith("get") ? 3 : method.startsWith("is") ? 2 : 0;
        return start == 0 || method.length() == start ? Optional.empty()
                : Optional.of(method.substring(start, start + 1).toLowerCase(Locale.ROOT)
                        + method.substring(start + 1));
    }

    private static boolean isCalled(final MethodNode method, final MethodInsnNode call) {
        return method.name.equals(call.name) && method.desc.equals(call.desc)
                && (method.access & Opcodes.ACC_ABSTRACT) == 0;
    }
}
