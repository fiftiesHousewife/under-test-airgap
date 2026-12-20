package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.Places;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// The sites where a method makes one of the application's error types, by its constructor or by a static method of
// another class that returns one; its code the text it is made with. The error type's own class making one is left
// to the calls into it
final class ErrorReports {

    private final MethodConditions conditions;
    private final Set<String> errorTypes;

    ErrorReports(final MethodConditions conditions, final Set<String> errorTypes) {
        this.conditions = conditions;
        this.errorTypes = errorTypes;
    }

    List<PathTo> of() {
        final List<PathTo> paths = new ArrayList<>();
        if (errorTypes.contains(conditions.getOwner())) {
            return paths;
        }
        for (int at = 0; at < conditions.getMethod().instructions.size(); at++) {
            final AbstractInsnNode each = conditions.getMethod().instructions.get(at);
            if (each instanceof MethodInsnNode && makesAnError((MethodInsnNode) each)) {
                paths.addAll(at((MethodInsnNode) each, at));
            }
        }
        return paths;
    }

    private boolean makesAnError(final MethodInsnNode call) {
        if ("<init>".equals(call.name)) {
            return errorTypes.contains(call.owner);
        }
        final Type returned = Type.getReturnType(call.desc);
        return call.getOpcode() == Opcodes.INVOKESTATIC && returned.getSort() == Type.OBJECT
                && errorTypes.contains(returned.getInternalName());
    }

    private List<PathTo> at(final MethodInsnNode call, final int at) {
        final Site site = Site.builder()
                .where(Places.of(conditions, at))
                .at(at)
                .failure(new Constant("error reported"))
                .arguments(Actuals.at(conditions, call, at).getArguments())
                .build();
        final List<PathTo> paths = new ArrayList<>();
        conditions.of(at).forEach(way -> paths.add(new PathTo(way, site)));
        return paths;
    }
}
