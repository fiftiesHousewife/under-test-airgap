package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import java.util.List;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodNode;

// A handler's parameter as its declarations show it (see Declarations): its annotations, from all of them, and its
// name, from the first that keeps it, by the parameters' names the compiler kept or by the local variables
final class Parameters {

    private Parameters() {
    }

    static List<AnnotationNode> annotations(final List<MethodNode> declared, final int i) {
        return declared.stream()
                .filter(m -> isAnnotated(m, i))
                .flatMap(m -> m.visibleParameterAnnotations[i].stream())
                .collect(Collectors.toList());
    }

    static String name(final List<MethodNode> declared, final int i, final int slot) {
        return declared.stream()
                .map(m -> nameIn(m, i, slot))
                .filter(name -> !name.isEmpty())
                .findFirst()
                .orElse("");
    }

    private static boolean isAnnotated(final MethodNode m, final int i) {
        return m.visibleParameterAnnotations != null && i < m.visibleParameterAnnotations.length
                && m.visibleParameterAnnotations[i] != null;
    }

    private static String nameIn(final MethodNode m, final int i, final int slot) {
        if (m.parameters != null && i < m.parameters.size() && m.parameters.get(i).name != null) {
            return m.parameters.get(i).name;
        }
        return m.localVariables == null ? "" : m.localVariables.stream()
                .filter(v -> v.index == slot)
                .map((LocalVariableNode v) -> v.name)
                .findFirst()
                .orElse("");
    }
}
