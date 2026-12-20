package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Checked;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import static org.assertj.core.api.Assertions.assertThat;

class MethodConditionsTest {

    private static final String OWNER = Type.getInternalName(Checked.class);

    private static List<List<Condition>> atThrow(final String name, final int which)
            throws IOException, AnalyzerException {
        final MethodNode method = Fixtures.method(Checked.class, name);
        int seen = 0;
        for (int at = 0; at < method.instructions.size(); at++) {
            if (method.instructions.get(at).getOpcode() == Opcodes.ATHROW && seen++ == which) {
                return MethodConditions.of(OWNER, method).of(at);
            }
        }
        throw new IOException(name);
    }


    @Test
    @DisplayName("The ways to an instruction are read once for its method")
    void readsTheWaysToAnInstructionOnce() throws IOException, AnalyzerException {
        final MethodConditions conditions = MethodConditions.of(OWNER, Fixtures.method(Checked.class, "validate"));
        assertThat(conditions.of(3)).isSameAs(conditions.of(3));
    }

    @Test
    @DisplayName("A throw runs under the condition of the branch that leads to it")
    void readsTheBranchThatLeadsToAThrow() throws IOException, AnalyzerException {
        assertThat(atThrow("validate", 0)).hasToString("[[p1 == null]]");
    }

    @Test
    @DisplayName("A check that throws before a later one is passed, not a condition the later one is under")
    void passesAnEarlierCheckThatThrows() throws IOException, AnalyzerException {
        assertThat(atThrow("validate", 1)).hasToString("[[p2 < 18]]");
    }

    @Test
    @DisplayName("A throw inside two branches runs under both their conditions, nearest first")
    void readsNestedBranchesNearestFirst() throws IOException, AnalyzerException {
        assertThat(atThrow("nested", 0)).hasToString("[[p1 < 1000, p2 != 0]]");
    }

    @Test
    @DisplayName("A switch's side runs when the value is one of the cases that lead to it")
    void readsTheCasesOfASwitch() throws IOException, AnalyzerException {
        assertThat(atThrow("chosen", 0)).hasToString("[[p1 in [1, 2]]]");
    }

    @Test
    @DisplayName("Each value branches merge holds the conditions of the branch that made it")
    void holdsEachMergedValuesBranch() throws IOException, AnalyzerException {
        final MethodNode method = Fixtures.method(Checked.class, "linked");
        int at = method.instructions.size() - 1;
        while (method.instructions.get(at).getOpcode() != Opcodes.IRETURN) {
            at--;
        }
        assertThat(MethodConditions.of(OWNER, method).getExpressions().onStack(at, 0))
                .hasToString("one of [1 when [[p2 != 0, p1 != 0]], 0 when [[p1 == 0], [p2 == 0, p1 != 0]]]");
    }
}
