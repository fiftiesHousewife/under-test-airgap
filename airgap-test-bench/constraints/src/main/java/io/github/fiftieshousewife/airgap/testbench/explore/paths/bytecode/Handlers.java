package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import java.util.function.UnaryOperator;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

// Whether a handler in the method catches an exception of a type thrown at an instruction: one whose try block
// covers it and whose type is the thrown type or one of its superclasses, or any type for a finally block
final class Handlers {

    private final MethodNode method;
    private final UnaryOperator<String> superclassOf;

    Handlers(final MethodNode method, final UnaryOperator<String> superclassOf) {
        this.method = method;
        this.superclassOf = superclassOf;
    }

    boolean catches(final int at, final String thrown) {
        return method.tryCatchBlocks.stream().anyMatch(block -> covers(block, at) && catchesType(block.type, thrown));
    }

    private boolean covers(final TryCatchBlockNode block, final int at) {
        return at >= method.instructions.indexOf(block.start) && at < method.instructions.indexOf(block.end);
    }

    private boolean catchesType(final String caught, final String thrown) {
        for (String type = thrown; type != null; type = superclassOf.apply(type)) {
            if (caught == null || caught.equals(type)) {
                return true;
            }
        }
        return false;
    }
}
