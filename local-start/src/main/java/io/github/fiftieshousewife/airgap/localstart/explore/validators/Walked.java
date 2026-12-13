package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import lombok.Value;
import org.objectweb.asm.tree.AbstractInsnNode;

// Where a walk through the instructions ended (see Walks), with the instruction that made the error, if it ended in one
@Value
class Walked {

    enum Ending { ERROR, PASS, UNKNOWN }

    Ending ending;
    AbstractInsnNode error;

    static Walked failed(final AbstractInsnNode at) {
        return new Walked(Ending.ERROR, at);
    }

    static Walked pass() {
        return new Walked(Ending.PASS, null);
    }

    static Walked unknown() {
        return new Walked(Ending.UNKNOWN, null);
    }

    boolean is(final Ending other) {
        return ending == other;
    }
}
