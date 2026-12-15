package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The parameters of a method a lambda it makes captures, each by its place from 0, as a filter comparing each
// constant with the value the method was passed captures that value
final class CapturedParameters {

    private final Sources sources;

    CapturedParameters(final String owner, final MethodNode method) {
        this.sources = new Sources(owner, method);
    }

    List<Integer> of(final InvokeDynamicInsnNode lambda) {
        final int captured = Type.getArgumentTypes(lambda.desc).length;
        return IntStream.range(0, captured).mapToObj(below -> sources.onStack(lambda, below)
                .map(sources::parameterOf).orElse(OptionalInt.empty()))
                .filter(OptionalInt::isPresent).map(OptionalInt::getAsInt).collect(Collectors.toList());
    }
}
