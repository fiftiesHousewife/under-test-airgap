package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Value;

// A check of a field the body was read for against a constant, the field on the left: the field's path, the methods
// its value passed through, such as length, unboxing left out, the comparison and the constant; and where the value
// is an enum's own test of which constant it is, the constants it is true for
@Value
class Compared {

    private static final Map<String, String> MIRRORED = mirrorImages();
    private static final Pattern GETTER = Pattern.compile("(?:get|is)([A-Z]\\w*)");
    private static final Pattern UNBOXING = Pattern.compile("(?:int|long|double|float|short|byte|boolean)Value");
    String path;
    String reader;
    List<String> calls;
    String operator;
    String constant;
    List<String> trueFor;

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

    private static Compared of(final Origin value, final String operator, final String constant) {
        final List<String> calls = value.getCalls().stream().filter(call -> !UNBOXING.matcher(call).matches())
                .collect(Collectors.toList());
        if (value.getPath().isEmpty()) {
            final String getter = calls.remove(0);
            return new Compared(property(getter), getter, Collections.unmodifiableList(calls), operator, constant,
                    value.getTrueFor());
        }
        return new Compared(value.getPath(), value.getReader(), Collections.unmodifiableList(calls), operator,
                constant, value.getTrueFor());
    }

    // The path of a field read from the body and compared as it was read, through no other call but unboxing
    static Optional<String> pathOf(final Origin value) {
        return isField(value) && value.getConstant() == null ? Optional.of(of(value, "", "")).filter(read -> read
                .getCalls().isEmpty()).map(Compared::getPath) : Optional.empty();
    }

    // A value read from the body by a name, or a getter called on the entry's own parameter, which the body was
    // read into
    private static boolean isField(final Origin origin) {
        return !origin.getPath().isEmpty() || origin.getParameter() >= 0 && !origin.getCalls().isEmpty()
                && GETTER.matcher(origin.getCalls().get(0)).matches();
    }

    private static String property(final String getter) {
        final Matcher matched = GETTER.matcher(getter);
        return matched.matches() ? matched.group(1).substring(0, 1).toLowerCase(Locale.ROOT)
                + matched.group(1).substring(1) : getter;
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
