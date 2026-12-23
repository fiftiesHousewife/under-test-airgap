package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.ParameterNode;

class ParametersTest {

    @Test
    @DisplayName("A parameter's name comes from the names the compiler kept, in a class built with no local variables")
    void namesAParameterFromTheNamesTheCompilerKept() {
        final MethodNode handler = new MethodNode(Opcodes.ACC_PUBLIC, "read", "(Ljava/lang/Long;)V", null, null);
        handler.parameters = List.of(new ParameterNode("loanId", 0));
        assertEquals("loanId", Parameters.name(List.of(handler), 0, 1));
    }
}
