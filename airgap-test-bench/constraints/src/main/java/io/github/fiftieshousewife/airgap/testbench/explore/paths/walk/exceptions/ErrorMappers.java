package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.TypeHierarchy;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The application's exception mappers: the code and HTTP status each gives an exception, and the types of the errors a
 * client error's constructor takes a list of.
 */
public final class ErrorMappers {

    private static final Set<String> TOO_WIDE = new HashSet<>(Arrays.asList("java/lang/Throwable",
            "java/lang/Object"));
    private static final Pattern LISTED = Pattern.compile("Ljava/util/(?:List|Collection|Set)<L([\\w/$]+);>");
    private static final int FIRST_ERROR_STATUS = 400;
    private static final int PAST_ERROR_STATUS = 600;

    private final ClassIndex classes;
    private final TypeHierarchy types;
    private final Map<String, String> codes = new HashMap<>();
    private final Map<String, String> statuses = new HashMap<>();
    private final Set<String> listed = new HashSet<>();

    public ErrorMappers(final ClassIndex classes, final TypeHierarchy types) {
        this.classes = classes;
        this.types = types;
        new ArrayList<>(classes.names()).forEach(this::readMapper);
        new ArrayList<>(statuses.keySet()).forEach(this::readErrorTypes);
    }

    public Set<String> errorTypes() {
        return Collections.unmodifiableSet(listed);
    }

    /** @return whether the mapper of the type or its nearest superclass with one gives a 4xx status */
    public boolean isClientError(final String type) {
        return statusOf(type) / 100 == StatusNumbers.BAD_REQUEST / 100;
    }

    /**
     * @return the status the mapper of the type or its nearest superclass with one gives; else a server error, as an
     *     exception no mapper handles ends the request with one
     */
    public int statusOf(final String type) {
        return types.ancestors(type)
                .stream()
                .filter(statuses::containsKey)
                .findFirst()
                .map(t -> StatusNumbers.of(statuses.get(t)))
                .orElse(StatusNumbers.SERVER_ERROR);
    }

    /** @return the code the mapper of the type or a superclass gives it, or null */
    public String codeOf(final String type) {
        return types.ancestors(type)
                .stream()
                .filter(codes::containsKey)
                .findFirst()
                .map(codes::get)
                .orElse(null);
    }

    private void readMapper(final String owner) {
        final ClassNode n = classes.node(owner);
        if (n != null && n.interfaces.stream().anyMatch(i -> i.endsWith("/ExceptionMapper"))) {
            n.methods.stream()
                    .filter(ErrorMappers::isToResponse)
                    .forEach(m -> readMapper(m, Type.getArgumentTypes(m.desc)[0].getInternalName()));
        }
    }

    private static boolean isToResponse(final MethodNode m) {
        final Type[] ps = Type.getArgumentTypes(m.desc);
        return "toResponse".equals(m.name) && ps.length == 1 && isSpecific(ps[0]);
    }

    private static boolean isSpecific(final Type t) {
        return t.getSort() == Type.OBJECT && !TOO_WIDE.contains(t.getInternalName());
    }

    private void readMapper(final MethodNode m, final String type) {
        final AbstractInsnNode[] ins = m.instructions.toArray();
        Arrays.stream(ins)
                .map(ErrorMappers::codeIn)
                .filter(Objects::nonNull)
                .findFirst()
                .ifPresent(code -> codes.putIfAbsent(type, code));
        Arrays.stream(ins)
                .map(ErrorMappers::statusIn)
                .filter(Objects::nonNull)
                .findFirst()
                .ifPresent(status -> statuses.putIfAbsent(type, status));
    }

    private static String codeIn(final AbstractInsnNode in) {
        final Object cst = in instanceof LdcInsnNode ? ((LdcInsnNode) in).cst : null;
        return cst instanceof String && Codes.isCode((String) cst) ? (String) cst : null;
    }

    private static String statusIn(final AbstractInsnNode in) {
        if (in instanceof FieldInsnNode && ((FieldInsnNode) in).owner.endsWith("Response$Status")) {
            return ((FieldInsnNode) in).name;
        }
        return numberIn(in);
    }

    private static String numberIn(final AbstractInsnNode in) {
        final int status = in instanceof IntInsnNode ? ((IntInsnNode) in).operand : 0;
        return status >= FIRST_ERROR_STATUS && status < PAST_ERROR_STATUS ? String.valueOf(status) : null;
    }

    private void readErrorTypes(final String type) {
        final ClassNode n = classes.node(type);
        if (n == null || !isClientError(type)) {
            return;
        }
        n.methods.stream()
                .filter(m -> "<init>".equals(m.name) && m.signature != null)
                .forEach(m -> addListed(m.signature));
    }

    private void addListed(final String signature) {
        final Matcher each = LISTED.matcher(signature);
        while (each.find()) {
            if (!each.group(1).startsWith("java/")) {
                listed.add(each.group(1));
            }
        }
    }
}
