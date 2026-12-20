package io.github.fiftieshousewife.airgap.testbench.explore.paths.classes;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodNode;

// The status a JAX-RS exception mapper responds with for the type it maps: the first Response.Status it reads in its
// toResponse, or the first number from 400 to 599 it pushes. A client error is a status of 400 to 499, by number or
// by name
final class MapperStatuses {

    private static final String STATUS = "Response$Status";
    private static final int LEAST = 400;
    private static final int MOST = 599;
    private static final Set<String> CLIENT_ERRORS = new HashSet<>(Arrays.asList("BAD_REQUEST", "NOT_FOUND",
            "FORBIDDEN", "CONFLICT", "UNAUTHORIZED", "PRECONDITION_FAILED", "UNPROCESSABLE_ENTITY",
            "METHOD_NOT_ALLOWED", "NOT_ACCEPTABLE"));

    private MapperStatuses() {
    }

    static Map<String, String> of(final Iterable<ClassNode> classes) {
        return MapperCodes.fromMappers(classes, MapperStatuses::statusOf);
    }

    static boolean isClientError(final String status) {
        return status.startsWith("4") || CLIENT_ERRORS.contains(status);
    }

    private static Optional<String> statusOf(final MethodNode toResponse) {
        for (final AbstractInsnNode each : toResponse.instructions) {
            final Optional<String> status = named(each).map(Optional::of).orElseGet(() -> numbered(each));
            if (status.isPresent()) {
                return status;
            }
        }
        return Optional.empty();
    }

    private static Optional<String> named(final AbstractInsnNode instruction) {
        return instruction instanceof FieldInsnNode && ((FieldInsnNode) instruction).owner.endsWith(STATUS)
                ? Optional.of(((FieldInsnNode) instruction).name) : Optional.empty();
    }

    private static Optional<String> numbered(final AbstractInsnNode instruction) {
        if (!(instruction instanceof IntInsnNode)) {
            return Optional.empty();
        }
        final int number = ((IntInsnNode) instruction).operand;
        return number >= LEAST && number <= MOST ? Optional.of(String.valueOf(number)) : Optional.empty();
    }
}
