package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// A read of a field: of the object the method runs on, the value the method stored in it earlier, as a constructor
// that sets a field and then checks it does; and the accessors JPA weaving adds to an entity, read as its fields
final class FieldReads {

    private static final Parameter THIS = new Parameter(0);
    private static final String[] WOVEN_READS = {"_persistence_get_", "$$_hibernate_read_"};
    private static final String[] WOVEN_WRITES = {"_persistence_set_", "$$_hibernate_write_"};
    private final MethodExpressions method;

    FieldReads(final MethodExpressions method) {
        this.method = method;
    }

    Expression of(final String name, final Expression receiver, final int at) {
        if (THIS.equals(receiver)) {
            final Optional<Expression> stored = storedBefore(name, at);
            if (stored.isPresent()) {
                return stored.get();
            }
        }
        return FieldOf.of(name, receiver);
    }

    static Optional<String> wovenRead(final MethodInsnNode call) {
        return Type.getArgumentTypes(call.desc).length == 0 ? fieldAfter(call.name, WOVEN_READS) : Optional.empty();
    }

    private Optional<Expression> storedBefore(final String name, final int at) {
        for (int each = at - 1; each >= 0; each--) {
            final AbstractInsnNode instruction = method.instruction(each);
            if (stores(instruction, name) && THIS.equals(method.onStack(each, 1))) {
                return Optional.of(method.onStack(each, 0));
            }
        }
        return Optional.empty();
    }

    private static boolean stores(final AbstractInsnNode instruction, final String name) {
        if (instruction.getOpcode() == Opcodes.PUTFIELD) {
            return name.equals(((FieldInsnNode) instruction).name);
        }
        return instruction instanceof MethodInsnNode
                && fieldAfter(((MethodInsnNode) instruction).name, WOVEN_WRITES).filter(name::equals).isPresent()
                && Type.getArgumentTypes(((MethodInsnNode) instruction).desc).length == 1;
    }

    private static Optional<String> fieldAfter(final String methodName, final String... prefixes) {
        for (final String prefix : prefixes) {
            if (methodName.startsWith(prefix)) {
                return Optional.of(methodName.substring(prefix.length()));
            }
        }
        return Optional.empty();
    }
}
