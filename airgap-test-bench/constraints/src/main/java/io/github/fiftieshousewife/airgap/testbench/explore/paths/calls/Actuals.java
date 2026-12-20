package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.KnownValues;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.JsonCalls;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Substitution;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodInsnNode;

// The value each of a callee's parameter slots holds where it is called: the object called on in slot 0 of an
// instance method, then the arguments, a long or a double taking two slots
final class Actuals {

    private Actuals() {
    }

    static Substitution of(final CallOf call) {
        return of(slots(call));
    }

    // Each call, once in the caller's terms, is read again as a read of the request's JSON: a loop over a parameter
    // is a loop over a JSON array once the parameter is known to be one. As in the spike of the explorer's core, no
    // other value is worked out again: what a call returns was put in where the call was read
    static Substitution of(final Map<Integer, Expression> slots) {
        final KnownValues values = new JsonCalls();
        return new Substitution() {
            @Override
            public Expression of(final Parameter parameter) {
                return slots.getOrDefault(parameter.getSlot(), new Unknown("argument"));
            }

            @Override
            public Expression called(final CallOf call) {
                return values.of(call).orElse(call);
            }
        };
    }

    // The call at an instruction, its receiver and arguments as the method's values
    static CallOf at(final MethodConditions conditions, final MethodInsnNode call, final int at) {
        final int count = Type.getArgumentTypes(call.desc).length;
        return CallOf.builder()
                .owner(call.owner)
                .name(call.name)
                .descriptor(call.desc)
                .arguments(conditions.getExpressions().arguments(at, count))
                .receiver(call.getOpcode() == Opcodes.INVOKESTATIC ? null
                        : conditions.getExpressions().onStack(at, count))
                .build();
    }

    static Map<Integer, Expression> slots(final CallOf call) {
        final Type[] types = Type.getArgumentTypes(call.getDescriptor());
        final Map<Integer, Expression> slots = new HashMap<>();
        int slot = 0;
        if (call.getReceiver() != null) {
            slots.put(slot++, call.getReceiver());
        }
        for (int each = 0; each < types.length; each++) {
            slots.put(slot, call.getArguments().get(each));
            slot += types[each].getSize();
        }
        return slots;
    }
}
