package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Value;

// A check of a field the body was read for against a constant, the field on the left: the field's path, the methods
// its value passed through, such as length, unboxing left out, the comparison and the constant
@Value
class Compared {

    private static final Map<String, String> MIRRORED = mirrorImages();
    private static final Pattern UNBOXING = Pattern.compile("(?:int|long|double|float|short|byte|boolean)Value");
    String path;
    List<String> calls;
    String operator;
    String constant;

    static Optional<Compared> of(final Check check) {
        if (isField(check.getLeft()) && check.getRight().getConstant() != null) {
            return Optional.of(of(check.getLeft(), check.getOperator(), check.getRight().getConstant()));
        }
        if (isField(check.getRight()) && check.getLeft().getConstant() != null) {
            return Optional.of(of(check.getRight(), MIRRORED.getOrDefault(check.getOperator(), check.getOperator()),
                    check.getLeft().getConstant()));
        }
        return Optional.empty();
    }

    private static Compared of(final Origin field, final String operator, final String constant) {
        return new Compared(field.getPath(), Collections.unmodifiableList(field.getCalls().stream()
                .filter(call -> !UNBOXING.matcher(call).matches()).collect(Collectors.toList())), operator, constant);
    }

    private static boolean isField(final Origin origin) {
        return !origin.getPath().isEmpty();
    }

    private static Map<String, String> mirrorImages() {
        final Map<String, String> mirrored = new HashMap<>();
        mirrored.put("<", ">");
        mirrored.put(">", "<");
        mirrored.put("<=", ">=");
        mirrored.put(">=", "<=");
        return mirrored;
    }
}
