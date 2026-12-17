package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origins;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

// What a method does to the object it is called on: whether every return returns that object, and each of its fields
// set from a parameter, by the parameter's place
final class OwnStores {

    private final Origins origins;
    private final MethodNode method;

    OwnStores(final Origins origins, final MethodNode method) {
        this.origins = origins;
        this.method = method;
    }

    boolean returnsThis() {
        final boolean instance = (method.access & Opcodes.ACC_STATIC) == 0;
        return instance && StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(each -> each.getOpcode() == Opcodes.ARETURN)
                .allMatch(each -> origins.source(each, 0).filter(OwnStores::isThis).isPresent());
    }

    Map<String, Integer> stores() {
        final Map<String, Integer> stores = new HashMap<>();
        StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(each -> each.getOpcode() == Opcodes.PUTFIELD)
                .filter(each -> origins.source(each, 1).filter(OwnStores::isThis).isPresent())
                .forEach(each -> {
                    final int parameter = origins.onStack(each, 0).getParameter();
                    if (parameter >= 0) {
                        stores.put(((FieldInsnNode) each).name, parameter);
                    }
                });
        return stores;
    }

    private static boolean isThis(final AbstractInsnNode loaded) {
        return loaded.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) loaded).var == 0;
    }
}
