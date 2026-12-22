package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Flags;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Orders;
import java.io.IOException;
import java.io.InputStream;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class LoopExitsTest {

    private static Loops loops(final Class<?> type, final String name) throws IOException, AnalyzerException {
        final ClassNode c = new ClassNode();
        try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            new ClassReader(in).accept(c, 0);
        }
        final MethodNode m = c.methods.stream()
                .filter(x -> name.equals(x.name))
                .findFirst()
                .orElseThrow(IllegalStateException::new);
        final Flow flow = new Flow(m);
        flow.analyse(Type.getInternalName(type), true);
        return new Loops(flow);
    }

    private static int lastStore(final Loops loops, final int opcode) {
        final MethodNode m = loops.method();
        return IntStream.range(0, m.instructions.size())
                .filter(i -> m.instructions.get(i).getOpcode() == opcode)
                .max()
                .orElse(-1);
    }

    @Test
    @DisplayName("A loop is left before a place only where a throw or a jump out is reached without passing it")
    void findsTheWaysOutBeforeAPlace() throws IOException, AnalyzerException {
        final Loops flags = loops(Flags.class, "create");
        final Loops named = loops(Orders.class, "named");
        assertAll(
                () -> assertThat(new LoopExits(flags).mayLeaveBefore(lastStore(flags, Opcodes.ISTORE))).isFalse(),
                () -> assertThat(new LoopExits(named).mayLeaveBefore(lastStore(named, Opcodes.ISTORE))).isTrue());
    }
}
