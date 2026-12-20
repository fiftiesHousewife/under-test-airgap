package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;

// The JSON kind each field is sent as, so no edit sends another: the kind a condition checks it is, else number where
// its value goes into a call that returns a number, as a parse does, else the kind the example holds, as the document
// ranks below the code but above a guess
final class FieldKinds {

    private static final Set<String> NUMBERS = new HashSet<>(Arrays.asList("I", "J", "D", "F", "S",
            "Ljava/lang/Integer;", "Ljava/lang/Long;", "Ljava/lang/Double;", "Ljava/lang/Float;",
            "Ljava/math/BigDecimal;", "Ljava/math/BigInteger;"));
    private final Map<FieldPath, String> byField = new HashMap<>();
    private final Map<FieldPath, String> inExample = new HashMap<>();

    static FieldKinds of(final List<PathTo> paths, final Object example) {
        final FieldKinds kinds = new FieldKinds();
        kinds.inExample.putAll(ExampleKinds.of(example));
        kinds.byField.putAll(kinds.inExample);
        paths.forEach(path -> path.getConditions().forEach(kinds::parsed));
        paths.forEach(path -> path.getConditions().forEach(kinds::checked));
        return kinds;
    }

    // Whether the field may be sent the value: any value where its kind isn't known
    boolean allows(final FieldPath field, final Object value) {
        final String kind = byField.get(field);
        return kind == null || ExampleKinds.kindOf(value).map(kind::equals).orElse(true);
    }

    // Each field the example holds as another kind than the code reads it as
    List<String> getConflicts() {
        return byField.entrySet().stream()
                .filter(each -> inExample.containsKey(each.getKey())
                        && !inExample.get(each.getKey()).equals(each.getValue()))
                .map(each -> String.format(Locale.ROOT, "%s: the example holds a %s, the code reads a %s",
                        each.getKey(), inExample.get(each.getKey()), each.getValue()))
                .sorted()
                .collect(Collectors.toList());
    }

    private void checked(final Condition condition) {
        if ("is not".equals(condition.getOperator()) && condition.getRight() instanceof Constant) {
            FieldPath.of(condition.getLeft()).ifPresent(field -> byField.put(field,
                    String.valueOf(((Constant) condition.getRight()).getHeld())));
        }
    }

    private void parsed(final Condition condition) {
        for (final Expression part : Parts.of(condition)) {
            if (part instanceof CallOf && returnsANumber((CallOf) part)) {
                ((CallOf) part).getArguments().forEach(argument -> readIn(argument)
                        .ifPresent(field -> byField.put(field, "number")));
            }
        }
    }

    private static boolean returnsANumber(final CallOf call) {
        return call.getDescriptor() != null
                && NUMBERS.contains(Type.getReturnType(call.getDescriptor()).getDescriptor());
    }

    // The one field an argument reads, through the calls on it, as its text is read with getAsString
    private static Optional<FieldPath> readIn(final Expression argument) {
        Expression at = argument;
        while (at instanceof CallOf && ((CallOf) at).getReceiver() != null && ((CallOf) at).getArguments().isEmpty()) {
            at = ((CallOf) at).getReceiver();
        }
        return FieldPath.of(at).filter(field -> !field.isTop());
    }
}
