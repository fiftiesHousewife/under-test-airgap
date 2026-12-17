package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// The calls that read a value of the request by a name: a getter, by its property, a JDK class's such as isEmpty left
// out; or a call passed a text first, such as get("name"), by that text, unless it also takes a value read by a name,
// as a lookup does. Where getters read only the body, a getter reads by its property only when called on a value read
// by a name
final class NamedReads {

    private static final String SELF_TEST = "()Z";
    private static final Pattern GETTER = Pattern.compile("(?:get|is)([A-Z]\\w*)");
    private final Origins origins;
    private final boolean gettersOnTheBody;

    NamedReads(final Origins origins, final boolean gettersOnTheBody) {
        this.origins = origins;
        this.gettersOnTheBody = gettersOnTheBody;
    }

    // The value a call gives when it reads one by a name: the name, and the method that read it
    Optional<Origin> of(final MethodInsnNode call, final int arguments, final int steps) {
        final Optional<Origin> tested = selfTest(call, steps);
        if (tested.isPresent()) {
            return tested;
        }
        return readBy(call, arguments, steps).map(name -> Origin.builder().path(name).reader(call.name).build());
    }

    // A test with no arguments, such as isOpen(), called on a value made from a field by valueOf, as an enum's
    // constant is: no read of another field, but the enum's own test of which constant it was sent
    private Optional<Origin> selfTest(final MethodInsnNode call, final int steps) {
        if (!SELF_TEST.equals(call.desc) || call.owner.startsWith("java/")) {
            return Optional.empty();
        }
        final Origin receiver = origins.onStack(call, 0, steps);
        return isParsed(receiver) ? Optional.of(receiver.through(call.name).toBuilder()
                .test(call.owner + '.' + call.name + call.desc)
                .build()) : Optional.empty();
    }

    // Whether a call passed a text first also takes a value read by a name, as a repository's find("Purposes", id)
    // does: what it gives is a row found by that value, not a value the request was read for
    boolean isLookupBy(final MethodInsnNode call, final int arguments, final int steps) {
        for (int place = 0; place < arguments - 1; place++) {
            if (!origins.onStack(call, place, steps).getPath().isEmpty()) {
                return passedText(call, arguments).isPresent();
            }
        }
        return false;
    }

    private static boolean isParsed(final Origin value) {
        final List<String> calls = value.getCalls();
        return !value.getPath().isEmpty() && !calls.isEmpty() && "valueOf".equals(calls.get(calls.size() - 1));
    }

    private Optional<String> readBy(final MethodInsnNode call, final int arguments, final int steps) {
        if (arguments > 0) {
            return passedText(call, arguments);
        }
        if (gettersOnTheBody && origins.onStack(call, 0, steps).getPath().isEmpty()) {
            return Optional.empty();
        }
        return property(call);
    }

    private Optional<String> passedText(final MethodInsnNode call, final int arguments) {
        return origins.source(call, arguments - 1).filter(LdcInsnNode.class::isInstance)
                .map(written -> ((LdcInsnNode) written).cst).filter(String.class::isInstance).map(String.class::cast);
    }

    private static Optional<String> property(final MethodInsnNode call) {
        final Matcher getter = GETTER.matcher(call.name);
        if (!getter.matches() || call.owner.startsWith("java/")) {
            return Optional.empty();
        }
        return Optional.of(getter.group(1).substring(0, 1).toLowerCase(Locale.ROOT) + getter.group(1).substring(1));
    }
}
