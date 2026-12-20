package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.ValueKinds;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class MethodExpressionsTest {

    private static final String OWNER = Type.getInternalName(ValueKinds.class);

    private static String returned(final String name) throws IOException, AnalyzerException {
        final MethodNode method = Fixtures.method(ValueKinds.class, name);
        int at = method.instructions.size() - 1;
        while (!isReturn(method.instructions.get(at).getOpcode())) {
            at--;
        }
        return MethodExpressions.of(OWNER, method).onStack(at, 0).toString();
    }

    private static boolean isReturn(final int opcode) {
        return opcode >= Opcodes.IRETURN && opcode <= Opcodes.ARETURN;
    }


    @ParameterizedTest(name = "{0} returns {1}")
    @DisplayName("Each value a method returns is the expression of the instructions that made it")
    @CsvSource(delimiter = '|', value = {
        "parameter | p1",
        "text | \"x\"",
        "number | 5",
        "nothing | null",
        "staticField | Locale.ROOT",
        "field | p1.count",
        "call | p1.length()",
        "staticCall | Integer.parseInt(p0)",
        "made | new StringBuilder",
        "sum | (p1 + p2)",
        "stored | (p1 * 2)",
        "either | one of [1, 2]",
        "length | p1.length",
        "item | (p1 [] 1)",
        "widened | p1",
    })
    void followsEachValueBackToWhatMadeIt(final String name, final String expected)
            throws IOException, AnalyzerException {
        assertThat(returned(name)).isEqualTo(expected);
    }

    @Test
    @DisplayName("A value made from itself round a loop is unknown where the loop feeds it")
    void marksAValueMadeRoundALoop() throws IOException, AnalyzerException {
        assertThat(returned("counted")).contains("?loop");
    }
}
