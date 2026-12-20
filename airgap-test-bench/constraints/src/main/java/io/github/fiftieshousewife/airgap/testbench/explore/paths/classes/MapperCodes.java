package io.github.fiftieshousewife.airgap.testbench.explore.paths.classes;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The code a JAX-RS exception mapper gives each exception of the type it maps: the first constant in its toResponse
// that reads as a code, dotted words such as error.msg.resource.not.found
final class MapperCodes {

    private static final String MAPPER = "/ExceptionMapper";

    private MapperCodes() {
    }

    static Map<String, String> of(final Iterable<ClassNode> classes) {
        final Map<String, String> codes = new HashMap<>();
        for (final ClassNode each : classes) {
            if (each.interfaces.stream().anyMatch(name -> name.endsWith(MAPPER))) {
                each.methods.stream()
                        .filter(MapperCodes::isToResponse)
                        .forEach(method -> codeOf(method).ifPresent(code -> codes.putIfAbsent(mapped(method), code)));
            }
        }
        return codes;
    }

    private static boolean isToResponse(final MethodNode method) {
        final Type[] parameters = Type.getArgumentTypes(method.desc);
        return "toResponse".equals(method.name) && parameters.length == 1 && parameters[0].getSort() == Type.OBJECT
                && !"java/lang/Throwable".equals(parameters[0].getInternalName());
    }

    // Dotted words: a letter first, then letters, digits, '_', '-', '[' or ']', with a '.' between words
    static boolean isCode(final String text) {
        return !text.isEmpty() && Character.isLetter(text.charAt(0)) && isDotted(text)
                && text.chars().allMatch(each -> Character.isLetterOrDigit(each) || "_-[].".indexOf(each) >= 0);
    }

    private static boolean isDotted(final String text) {
        return text.contains(".") && !text.endsWith(".") && !text.contains("..");
    }

    private static String mapped(final MethodNode toResponse) {
        return Type.getArgumentTypes(toResponse.desc)[0].getInternalName();
    }

    private static Optional<String> codeOf(final MethodNode toResponse) {
        for (final AbstractInsnNode each : toResponse.instructions) {
            if (each instanceof LdcInsnNode && ((LdcInsnNode) each).cst instanceof String
                    && isCode((String) ((LdcInsnNode) each).cst)) {
                return Optional.of((String) ((LdcInsnNode) each).cst);
            }
        }
        return Optional.empty();
    }
}
