package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Texts;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

/**
 * What holds in a catch block: that a call in its try block threw. Each call there on a value from the method's
 * parameters, such as a date's parse of a body field, is a condition {@code throws}, with the type caught; any one of
 * them reaches the handler, so each is a way of its own.
 */
public final class Caught {

    private Caught() {
    }

    /**
     * @param conditions the method's conditions, which hold its code and its values
     * @param at an instruction's index
     * @return for an instruction in a catch block, each call in the try block that may have thrown, any one of which
     *     reaches it; else none
     */
    public static List<Condition> of(final MethodConditions conditions, final int at) {
        final List<Condition> threw = new ArrayList<>();
        final InsnList instructions = conditions.getMethod().instructions;
        for (final TryCatchBlockNode block : conditions.getMethod().tryCatchBlocks) {
            if (inHandler(instructions, instructions.indexOf(block.handler), at)) {
                addCalls(conditions, block, threw);
            }
        }
        return threw;
    }

    private static void addCalls(final MethodConditions conditions, final TryCatchBlockNode block,
            final List<Condition> threw) {
        final InsnList instructions = conditions.getMethod().instructions;
        final Constant caught = new Constant(block.type == null ? "anything" : Texts.simple(block.type));
        for (int at = instructions.indexOf(block.start); at < instructions.indexOf(block.end); at++) {
            if (takesValues(instructions.get(at))) {
                final Expression called = conditions.getExpressions().onStack(at + 1, 0);
                addIfOnParameters(called, caught, threw);
            }
        }
    }

    private static boolean takesValues(final AbstractInsnNode instruction) {
        return instruction instanceof MethodInsnNode
                && Type.getArgumentTypes(((MethodInsnNode) instruction).desc).length > 0;
    }

    private static void addIfOnParameters(final Expression called, final Constant caught,
            final List<Condition> threw) {
        if (called instanceof CallOf && called.readsParameters()) {
            threw.add(new Condition("throws", called, caught));
        }
    }

    // The handler's own instructions: from its start to its first return, throw or jump
    private static boolean inHandler(final InsnList instructions, final int handler, final int at) {
        if (at < handler) {
            return false;
        }
        for (int each = handler; each < at; each++) {
            if (endsBlock(instructions.get(each))) {
                return false;
            }
        }
        return true;
    }

    private static boolean endsBlock(final AbstractInsnNode instruction) {
        final int opcode = instruction.getOpcode();
        return instruction instanceof JumpInsnNode || opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN
                || opcode == Opcodes.ATHROW;
    }
}
