package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Builder;
import lombok.Value;
import org.objectweb.asm.tree.AbstractInsnNode;

/**
 * Where a value a comparison or a call takes came from: a parameter of the method, by its place among them; a constant
 * written in the code; a new array, whose constants are read where it is passed; a field of the object the method is
 * called on, by its name, which a call along the receiver chain set; or none of these, the value checked,
 * with the name it was read by, if any (a getter's property, or the text a read such as get("name") is passed) and
 * the method that read it, and
 * the methods it passed through on the way, such as length. Its type is the Java type, as a descriptor, that the
 * nearest call, field or parameter giving the value declares for it; none where nothing declares one. A value
 * passed through an equality, such as equals, holds the value it was found equal to or not. A value an enum's own
 * test was called on, such as {@code isOpen()}, holds the test, as its class's internal name, a dot, and its name and
 * descriptor, and, once read from that class, the constants it is true for. A value converted from a field, as by
 * {@code valueOf}, a parse or a type's own static factory such as {@code Type.fromName(text)}, holds the conversion's
 * name, and so does each value got from it, with whether it converted text or a number.
 */
@Value
@Builder(toBuilder = true)
public class Origin {

    @Builder.Default int parameter = -1;
    String constant;
    String field;
    AbstractInsnNode array;
    @Builder.Default String path = "";
    String reader;
    String type;
    @Builder.Default List<String> calls = Collections.emptyList();
    Origin against;
    String test;
    List<String> trueFor;
    String conversion;
    boolean fromText;

    static Origin checked() {
        return builder().build();
    }

    boolean isBound() {
        return parameter >= 0 || constant != null || array != null;
    }

    boolean isConverted() {
        return conversion != null;
    }

    // Whether the value is what the conversion gave, not a value got from it by a later call
    boolean isJustConverted() {
        return conversion != null && conversion.equals(calls.get(calls.size() - 1));
    }

    boolean isLength() {
        return calls.contains("length");
    }

    Origin through(final String call) {
        final List<String> more = new ArrayList<>(calls);
        more.add(call);
        return toBuilder().calls(more).build();
    }
}
