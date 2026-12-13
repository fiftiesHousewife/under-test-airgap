package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import lombok.Builder;
import lombok.Value;
import org.objectweb.asm.tree.AbstractInsnNode;

// One way a check fails, as a constraint on the value checked: its key in the API document's words, such as
// maxLength, required or allowed; the bound it is held to, a constant or a parameter of the check, moved by the step
// where the comparison is strict on whole numbers; the value checked; and the instruction that made the error
@Value
@Builder(toBuilder = true)
class Failing {

    static final String REQUIRED = "required";
    static final String ALLOWED = "allowed";

    String key;
    Origin bound;
    int step;
    Origin value;
    AbstractInsnNode error;
}
