package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

/** Which of a method's catch blocks around an instruction catches a type. */
public final class CatchBlocks {

    private final ClassIndex classes;
    private final Throwables throwables;

    public CatchBlocks(final ClassIndex classes, final Throwables throwables) {
        this.classes = classes;
        this.throwables = throwables;
    }

    /** @return whether a catch block of the method around the instruction catches the type */
    public boolean caught(final MethodNode m, final int i, final String type) {
        return m.tryCatchBlocks.stream().anyMatch(t -> covers(m, t, i) && catches(t, type));
    }

    static boolean covers(final MethodNode m, final TryCatchBlockNode t, final int i) {
        return i >= m.instructions.indexOf(t.start) && i < m.instructions.indexOf(t.end);
    }

    // Exception stands for the checked exceptions a block catches: an unchecked one is caught by a block of its own
    private boolean catches(final TryCatchBlockNode t, final String type) {
        return catchesAll(t) || "java/lang/Exception".equals(t.type) && !throwables.isRuntime(type)
                || isA(type, t.type);
    }

    private static boolean catchesAll(final TryCatchBlockNode t) {
        return t.type == null || "java/lang/Throwable".equals(t.type);
    }

    private boolean isA(final String type, final String caught) {
        for (String x = type; x != null; x = classes.supers().get(x)) {
            if (x.equals(caught)) {
                return true;
            }
        }
        return false;
    }
}
