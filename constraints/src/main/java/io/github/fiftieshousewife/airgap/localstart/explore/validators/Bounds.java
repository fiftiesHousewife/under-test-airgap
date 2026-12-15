package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;

// A way a check fails as the constraint it puts on a field, its bound read where it is known: a constant as written,
// moved by its step; a list or array of constants as the values allowed, each element stored into the new array
// between its making and the call; none where the bound isn't a constant, as a value the code works out at run time
final class Bounds {

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private final Origins origins;

    Bounds(final Origins origins) {
        this.origins = origins;
    }

    Optional<Declared> declared(final Failing failing, final Origin bound, final AbstractInsnNode call) {
        if (Failing.REQUIRED.equals(failing.getKey())) {
            return Optional.of(new Declared(true, Collections.emptyMap(), Collections.emptyList()));
        }
        if (Failing.ALLOWED.equals(failing.getKey())) {
            final List<String> allowed = bound.getArray() == null ? Collections.emptyList()
                    : stored(bound.getArray(), call);
            return allowed.isEmpty() ? Optional.empty()
                    : Optional.of(new Declared(false, Collections.emptyMap(), allowed));
        }
        return Optional.ofNullable(bound.getConstant()).filter(NUMBER.asPredicate()).map(text -> new Declared(false,
                Collections.singletonMap(failing.getKey(), moved(text, failing.getStep())), Collections.emptyList()));
    }

    private static String moved(final String text, final int step) {
        return step == 0 ? text : new BigDecimal(text).add(BigDecimal.valueOf(step)).toPlainString();
    }

    private List<String> stored(final AbstractInsnNode array, final AbstractInsnNode call) {
        final List<String> stored = new ArrayList<>();
        for (AbstractInsnNode at = array.getNext(); at != null && at != call; at = at.getNext()) {
            if (at.getOpcode() >= Opcodes.IASTORE && at.getOpcode() <= Opcodes.SASTORE) {
                Optional.ofNullable(origins.onStack(at, 0).getConstant()).ifPresent(stored::add);
            }
        }
        return stored;
    }
}
