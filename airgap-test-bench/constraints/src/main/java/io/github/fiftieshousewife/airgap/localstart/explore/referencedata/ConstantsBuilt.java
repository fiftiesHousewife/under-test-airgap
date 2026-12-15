package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The constants an enum's static initializer passes one of its constructor's parameters, one for each constant it
// builds with that constructor, in order; a constant built with a value worked out at run time has none
final class ConstantsBuilt {

    private ConstantsBuilt() {
    }

    static List<String> with(final Sources initializer, final MethodNode constructor, final int argument) {
        final int below = Type.getArgumentTypes(constructor.desc).length - 1 - argument;
        return Arrays.stream(initializer.analysedMethod().instructions.toArray())
                .filter(each -> each.getOpcode() == Opcodes.INVOKESPECIAL).map(MethodInsnNode.class::cast)
                .filter(call -> call.owner.equals(initializer.ownerName()) && call.name.equals(constructor.name)
                        && call.desc.equals(constructor.desc))
                .map(call -> initializer.onStack(call, below).flatMap(Sources::constantOf))
                .filter(Optional::isPresent).map(Optional::get).collect(Collectors.toList());
    }
}
