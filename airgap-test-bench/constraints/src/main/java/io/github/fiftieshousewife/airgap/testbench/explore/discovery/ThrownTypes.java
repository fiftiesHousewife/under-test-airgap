package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * The types a method may throw, where no failure shows which: each type it creates, if it throws at all. Read with
 * {@link ErrorTypes}, they give the items an exception gathers, when a try failed with no exception kept.
 */
public final class ThrownTypes {

    private ThrownTypes() {
    }

    /**
     * @param method a method of the application's
     * @return the internal names of the types it creates, if it holds a throw; none otherwise
     */
    public static Set<String> createdWhereThrown(final MethodNode method) {
        if (StreamSupport.stream(method.instructions.spliterator(), false)
                .noneMatch(each -> each.getOpcode() == Opcodes.ATHROW)) {
            return Collections.emptySet();
        }
        return StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(each -> each.getOpcode() == Opcodes.NEW)
                .map(each -> ((TypeInsnNode) each).desc)
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
