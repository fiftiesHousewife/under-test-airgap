package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

class SwitchCasesTest {

    @Test
    @DisplayName("A case's target holds the keys that lead to it, and the default the keys that leave it")
    void writesTheKeysOfEachTarget() {
        final LabelNode one = new LabelNode();
        final LabelNode other = new LabelNode();
        final LabelNode otherwise = new LabelNode();
        final TableSwitchInsnNode in = new TableSwitchInsnNode(1, 3, otherwise, one, other, one);
        final InsnList code = new InsnList();
        code.add(in);
        code.add(one);
        code.add(other);
        code.add(otherwise);
        code.add(new InsnNode(Opcodes.RETURN));
        assertAll(
                () -> assertThat(SwitchCases.operator(in, code.indexOf(one), code)).isEqualTo("switch in 1,3"),
                () -> assertThat(SwitchCases.operator(in, code.indexOf(otherwise), code))
                        .isEqualTo("switch not in 1,2,3"));
    }

    @Test
    @DisplayName("A lookup switch's keys are read as a table switch's are")
    void readsALookupSwitch() {
        final LabelNode one = new LabelNode();
        final LabelNode otherwise = new LabelNode();
        final LookupSwitchInsnNode in = new LookupSwitchInsnNode(otherwise, new int[] {7, 40}, new LabelNode[] {one,
            otherwise});
        final InsnList code = new InsnList();
        code.add(in);
        code.add(one);
        code.add(otherwise);
        assertThat(SwitchCases.operator(in, code.indexOf(otherwise), code)).isEqualTo("switch not in 7");
    }

    @Test
    @DisplayName("A value takes the cases listed, the default takes the rest, and anything else is not decided")
    void decidesWhetherAValueTakesTheCases() {
        assertAll(
                () -> assertThat(SwitchCases.takes("switch in 1,3", 3L)).contains(true),
                () -> assertThat(SwitchCases.takes("switch in 1,3", 2)).contains(false),
                () -> assertThat(SwitchCases.takes("switch not in 1,3", 2)).contains(true),
                () -> assertThat(SwitchCases.takes("switch not in ", 2)).contains(true),
                () -> assertThat(SwitchCases.takes("switch in 1", "1")).isEqualTo(Optional.empty()),
                () -> assertThat(SwitchCases.takes("switch->4", 1)).isEqualTo(Optional.empty()));
    }

    @Test
    @DisplayName("The cases a switch leaves are the default for those it takes, and the other way round")
    void negatesTheCasesTaken() {
        assertAll(
                () -> assertThat(SwitchCases.negated("switch in 1,2")).contains("switch not in 1,2"),
                () -> assertThat(SwitchCases.negated("switch not in 0")).contains("switch in 0"),
                () -> assertThat(SwitchCases.negated("==")).isEmpty());
    }
}
