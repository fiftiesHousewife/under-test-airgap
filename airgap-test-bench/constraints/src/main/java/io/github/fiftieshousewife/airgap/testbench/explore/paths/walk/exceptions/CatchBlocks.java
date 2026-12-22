package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.TypeHierarchy;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

/** Which of a method's catch blocks around an instruction catches a type. */
public final class CatchBlocks {

    private final TypeHierarchy types;

    public CatchBlocks(final TypeHierarchy types) {
        this.types = types;
    }

    /** @return whether a catch block of the method around the instruction catches the type */
    public boolean caught(final MethodNode m, final int i, final String type) {
        return m.tryCatchBlocks.stream().anyMatch(t -> covers(m, t, i) && catches(t.type, type));
    }

    /** @return whether the block is around the instruction */
    public static boolean covers(final MethodNode m, final TryCatchBlockNode t, final int i) {
        return i >= m.instructions.indexOf(t.start) && i < m.instructions.indexOf(t.end);
    }

    /**
     * @param caught the type a block catches, null for a block that catches all, as a finally's does
     * @return whether the block catches the type thrown. A block for Exception catches any type but an error, as every
     *     other throwable is an exception, even one whose superclasses can't all be read
     */
    public boolean catches(final String caught, final String thrown) {
        return catchesAll(caught) || "java/lang/Exception".equals(caught) && !types.isA(thrown, "java/lang/Error")
                || types.isA(thrown, caught);
    }

    private static boolean catchesAll(final String caught) {
        return caught == null || "java/lang/Throwable".equals(caught);
    }
}
