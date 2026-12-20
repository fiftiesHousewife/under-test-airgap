package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

// A switch's keys, each with the label it goes to
final class SwitchCases {

    private final List<Integer> keys;
    private final List<LabelNode> labels;

    private SwitchCases(final List<Integer> keys, final List<LabelNode> labels) {
        this.keys = keys;
        this.labels = labels;
    }

    static SwitchCases of(final AbstractInsnNode branch) {
        if (branch instanceof LookupSwitchInsnNode) {
            final LookupSwitchInsnNode lookup = (LookupSwitchInsnNode) branch;
            return new SwitchCases(lookup.keys, lookup.labels);
        }
        final TableSwitchInsnNode table = (TableSwitchInsnNode) branch;
        final List<Integer> keys = new ArrayList<>();
        for (int each = 0; each < table.labels.size(); each++) {
            keys.add(table.min + each);
        }
        return new SwitchCases(keys, table.labels);
    }

    List<Integer> leadingTo(final AbstractInsnNode side) {
        final List<Integer> leading = new ArrayList<>();
        for (int each = 0; each < keys.size(); each++) {
            if (labels.get(each) == side) {
                leading.add(keys.get(each));
            }
        }
        return leading;
    }

    List<Integer> all() {
        return Collections.unmodifiableList(keys);
    }
}
