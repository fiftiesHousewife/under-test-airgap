package io.github.fiftieshousewife.airgap.testbench.explore.paths.json;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.Places;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/**
 * The sites where a read of the request's JSON as an object, an array or a number throws, on a value of another kind:
 * each way to the read, with the condition that the value is not of the kind read.
 */
public final class WrongTypes {

    private static final Map<String, String> KINDS = new HashMap<>();

    static {
        KINDS.put("getAsJsonObject", "object");
        KINDS.put("getAsJsonArray", "array");
        KINDS.put("getAsLong", "number");
        KINDS.put("getAsInt", "number");
        KINDS.put("getAsBigDecimal", "number");
    }

    private WrongTypes() {
    }

    /**
     * @param conditions the method's conditions, which hold its code and its values
     * @return the ways to each such site in the method
     */
    public static List<PathTo> of(final MethodConditions conditions) {
        final List<PathTo> paths = new ArrayList<>();
        for (int at = 0; at < conditions.getMethod().instructions.size(); at++) {
            final AbstractInsnNode each = conditions.getMethod().instructions.get(at);
            if (each instanceof MethodInsnNode && isTypedRead((MethodInsnNode) each)) {
                paths.addAll(at(conditions, (MethodInsnNode) each, at));
            }
        }
        return paths;
    }

    /**
     * @param path a way to a site, in the terms of the method a request enters
     * @return whether it can be taken: false for a wrong-type site whose value, once its caller's values are known,
     *     is no read of the request's JSON
     */
    public static boolean isPossible(final PathTo path) {
        return path.getConditions().stream()
                .filter(condition -> "is not".equals(condition.getOperator()))
                .allMatch(condition -> JsonCalls.isRead(condition.getLeft())
                        || condition.getLeft().readsParameters());
    }

    private static boolean isTypedRead(final MethodInsnNode call) {
        return JsonCalls.isJson(call.owner) && KINDS.containsKey(call.name) && "()".equals(
                call.desc.substring(0, 2));
    }

    private static List<PathTo> at(final MethodConditions conditions, final MethodInsnNode call, final int at) {
        final Expression read = conditions.getExpressions().onStack(at, 0);
        if (!JsonCalls.isRead(read) && !read.readsParameters()) {
            return Collections.emptyList();
        }
        final String kind = KINDS.get(call.name);
        final Site site = Site.builder()
                .where(Places.of(conditions, at))
                .at(at)
                .failure(new Constant("wrong type"))
                .arguments(Collections.singletonList(new Constant(String.format(Locale.ROOT, "type.%s", kind))))
                .build();
        final List<PathTo> paths = new ArrayList<>();
        for (final List<Condition> way : conditions.of(at)) {
            final List<Condition> all = new ArrayList<>(way);
            all.add(new Condition("is not", read, new Constant(kind)));
            paths.add(new PathTo(all, site));
        }
        return paths;
    }
}
