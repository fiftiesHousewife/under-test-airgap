package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origins;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** The condition of each branch in one method, read for the side a path takes. */
public final class Checks {

    private static final String[] TAKEN = {"==", "!=", "<", ">=", ">", "<="};
    private static final Map<Integer, Integer> POSITIONS = jumpPlaces();
    private final MethodNode method;
    private final Origins origins;

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     */
    public Checks(final String owner, final MethodNode method) {
        this.method = method;
        this.origins = Origins.gettersOnTheBody(owner, method);
    }

    /**
     * @param on a branch and the side a path takes
     * @return the condition that holds on that side; none for a branch that isn't a comparison, such as a switch
     */
    public Optional<Check> of(final Dependence on) {
        final AbstractInsnNode branch = method.instructions.get(on.getBranch());
        if (!(branch instanceof JumpInsnNode)) {
            return Optional.empty();
        }
        final boolean jumps = method.instructions.indexOf(((JumpInsnNode) branch).label) == on.getSide();
        return operator(branch.getOpcode(), jumps).map(operator -> compared(branch, operator));
    }

    private Check compared(final AbstractInsnNode branch, final String operator) {
        final int opcode = branch.getOpcode();
        if (opcode >= Opcodes.IF_ICMPEQ && opcode <= Opcodes.IF_ACMPNE) {
            return new Check(origins.onStack(branch, 1), operator, origins.onStack(branch, 0));
        }
        return new Check(origins.onStack(branch, 0), operator, Origin.builder().constant(against(branch)).build());
    }

    // What a test of one value compares it with: null, false for a call or field giving a boolean, or else 0
    private String against(final AbstractInsnNode branch) {
        if (branch.getOpcode() == Opcodes.IFNULL || branch.getOpcode() == Opcodes.IFNONNULL) {
            return "null";
        }
        return origins.source(branch, 0).filter(Checks::givesBoolean).isPresent() ? "false" : "0";
    }

    private static boolean givesBoolean(final AbstractInsnNode made) {
        if (made instanceof MethodInsnNode) {
            return Type.getReturnType(((MethodInsnNode) made).desc).equals(Type.BOOLEAN_TYPE);
        }
        return made instanceof FieldInsnNode && Type.BOOLEAN_TYPE.getDescriptor().equals(((FieldInsnNode) made).desc);
    }

    // The comparison each conditional jump makes when it jumps, and its opposite when it falls through
    static Optional<String> operator(final int opcode, final boolean jumps) {
        return Optional.ofNullable(POSITIONS.get(opcode)).map(at -> TAKEN[jumps ? at : at ^ 1]);
    }

    // Each conditional jump's place in TAKEN: the tests of one value against zero, of two values, and against null
    private static Map<Integer, Integer> jumpPlaces() {
        final Map<Integer, Integer> positions = new HashMap<>();
        for (int at = 0; at < TAKEN.length; at++) {
            positions.put(Opcodes.IFEQ + at, at);
            positions.put(Opcodes.IF_ICMPEQ + at, at);
        }
        positions.put(Opcodes.IF_ACMPEQ, 0);
        positions.put(Opcodes.IF_ACMPNE, 1);
        positions.put(Opcodes.IFNULL, 0);
        positions.put(Opcodes.IFNONNULL, 1);
        return positions;
    }

    Origins valueOrigins() {
        return origins;
    }
}
