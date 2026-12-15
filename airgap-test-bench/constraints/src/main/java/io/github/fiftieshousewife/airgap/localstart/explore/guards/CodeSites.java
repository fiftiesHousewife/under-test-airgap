package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The checks that keep a failure's code from being recorded, in a method that loads the code as a constant: each test
// that jumps past it, as before a throw (see GuardReader), and each that jumps to the start of the statement that
// records it, as the conditions before the last of several joined with || compile, where the test's other result
// passes
final class CodeSites {

    private CodeSites() {
    }

    static List<GuardSite> of(final MethodNode method, final String code) {
        for (final AbstractInsnNode each : method.instructions) {
            if (each instanceof LdcInsnNode && code.equals(((LdcInsnNode) each).cst)) {
                final List<GuardSite> sites = new ArrayList<>(GuardReader.sitesBefore(method, each));
                sites.addAll(into(each));
                return sites;
            }
        }
        return Collections.emptyList();
    }

    // The tests that jump to where the last test before the code goes on to when it doesn't jump past it
    private static List<GuardSite> into(final AbstractInsnNode loaded) {
        final AbstractInsnNode last = lastTest(loaded);
        final List<GuardSite> sites = new ArrayList<>();
        for (AbstractInsnNode test = last == null ? null : GuardReader.previous(last); test != null;
                test = GuardReader.previous(test)) {
            if (isCheckedTest(test) && next(((JumpInsnNode) test).label) == next(last)) {
                sites.add(new GuardSite((MethodInsnNode) GuardReader.previous(test),
                        test.getOpcode() == Opcodes.IFEQ));
            }
        }
        return sites;
    }

    private static AbstractInsnNode lastTest(final AbstractInsnNode loaded) {
        AbstractInsnNode test = GuardReader.previous(loaded);
        while (test != null && !isCheckedTest(test)) {
            test = GuardReader.previous(test);
        }
        return test;
    }

    private static boolean isCheckedTest(final AbstractInsnNode test) {
        return GuardReader.isTest(test) && GuardReader.isCheck(GuardReader.previous(test));
    }

    private static AbstractInsnNode next(final AbstractInsnNode from) {
        AbstractInsnNode at = from.getNext();
        while (at != null && at.getOpcode() < 0) {
            at = at.getNext();
        }
        return at;
    }
}
