package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Texts;
import java.util.Locale;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LineNumberNode;

/** Where an instruction is, as the explorer's log shows it: its method's class, name and source line. */
public final class Places {

    private Places() {
    }

    /**
     * @param conditions the method's conditions, which hold its class and its code
     * @param at the instruction's index
     * @return such as {@code Validator.amount:36}, or line 0 where the class was compiled without lines
     */
    public static String of(final MethodConditions conditions, final int at) {
        return String.format(Locale.ROOT, "%s.%s:%d", Texts.simple(conditions.getOwner()),
                conditions.getMethod().name, line(conditions, at));
    }

    private static int line(final MethodConditions conditions, final int at) {
        for (AbstractInsnNode each = conditions.getMethod().instructions.get(at); each != null;
                each = each.getPrevious()) {
            if (each instanceof LineNumberNode) {
                return ((LineNumberNode) each).line;
            }
        }
        return 0;
    }
}
