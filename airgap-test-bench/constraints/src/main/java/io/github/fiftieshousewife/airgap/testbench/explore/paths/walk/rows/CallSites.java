package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// Whether the code a statement's record names, as class.method(File.java:line), made a call: that method calls the
// call's method on that line, or is the call's method itself, as a repository wrapper's own method is
final class CallSites {

    private static final Pattern FRAME = Pattern.compile("(.+)\\.([^.(]+)\\([^:()]*:(\\d+)\\)");

    private CallSites() {
    }

    static boolean madeAt(final Walker walker, final String caller, final CallTo call) {
        final Matcher frame = FRAME.matcher(caller);
        return frame.matches() && (isTheCall(frame, call) || callsOnLine(walker, frame, call));
    }

    private static boolean isTheCall(final Matcher frame, final CallTo call) {
        return ownerOf(frame).equals(call.getOwner()) && frame.group(2).equals(call.getName());
    }

    private static boolean callsOnLine(final Walker walker, final Matcher frame, final CallTo call) {
        final ClassNode owner = walker.node(ownerOf(frame));
        final int line = Integer.parseInt(frame.group(3));
        return owner != null && owner.methods.stream()
                .filter(m -> m.name.equals(frame.group(2)))
                .anyMatch(m -> callsOnLine(m, line, call));
    }

    private static String ownerOf(final Matcher frame) {
        return frame.group(1).replace('.', '/');
    }

    private static boolean callsOnLine(final MethodNode method, final int line, final CallTo call) {
        int current = -1;
        for (final AbstractInsnNode i : method.instructions) {
            if (i instanceof LineNumberNode) {
                current = ((LineNumberNode) i).line;
            } else if (current == line && isCallOf(i, call)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCallOf(final AbstractInsnNode i, final CallTo call) {
        return i instanceof MethodInsnNode
                && ((MethodInsnNode) i).owner.equals(call.getOwner())
                && ((MethodInsnNode) i).name.equals(call.getName());
    }
}
