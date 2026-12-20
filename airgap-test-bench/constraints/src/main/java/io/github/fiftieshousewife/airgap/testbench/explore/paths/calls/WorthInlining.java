package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Concat;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

// Whether a method's returned value is put into its callers in place of the call: only one the request can decide,
// as it reads the request's JSON, is a parameter, a list's item or text built from parts, reads only the object
// called on, such as a field the constructor stored, or is worked out from the parameters by the JDK's calls alone.
// Any other stays a call, so values the request doesn't decide don't grow every way through them
final class WorthInlining {

    private static final Parameter THIS = new Parameter(0);
    private static final Map<Class<?>, Predicate<Expression>> ON_RECEIVER_ONLY = onReceiverOnlyByKind();

    private WorthInlining() {
    }

    static boolean of(final Expression returned) {
        return isPassedOn(returned) || readsJson(returned) || onReceiverOnly(returned) || jdkOnly(returned);
    }

    private static boolean isPassedOn(final Expression returned) {
        return returned instanceof Parameter || returned instanceof Concat || returned instanceof JsonItem;
    }

    // A value the JDK's own calls work out from the parameters, which evaluating decides with no method run
    private static boolean jdkOnly(final Expression returned) {
        return returned.readsParameters() && Parts.within(returned).stream()
                .filter(CallOf.class::isInstance)
                .allMatch(call -> ((CallOf) call).getOwner().startsWith("java/"));
    }

    private static boolean readsJson(final Expression returned) {
        return Parts.within(returned).stream().anyMatch(part -> part instanceof JsonRead || part instanceof JsonItem
                || part instanceof JsonKey || part instanceof ParsedJson);
    }

    private static boolean onReceiverOnly(final Expression value) {
        return value != null && ON_RECEIVER_ONLY.getOrDefault(value.getClass(), ignored -> false).test(value);
    }

    private static Map<Class<?>, Predicate<Expression>> onReceiverOnlyByKind() {
        final Map<Class<?>, Predicate<Expression>> kinds = new HashMap<>();
        kinds.put(Constant.class, ignored -> true);
        kinds.put(FieldOf.class, value -> fieldOnReceiver((FieldOf) value));
        kinds.put(Merged.class, value -> mergedOnReceiver((Merged) value));
        kinds.put(Arithmetic.class, value -> arithmeticOnReceiver((Arithmetic) value));
        kinds.put(Concat.class, value -> ((Concat) value).getParts().stream()
                .allMatch(part -> part instanceof Parameter || onReceiverOnly(part)));
        return kinds;
    }

    private static boolean fieldOnReceiver(final FieldOf field) {
        return THIS.equals(field.getReceiver()) || onReceiverOnly(field.getReceiver());
    }

    // A merge of values read from the object, not of constants alone
    private static boolean mergedOnReceiver(final Merged merged) {
        return merged.getValues().stream().allMatch(WorthInlining::onReceiverOnly)
                && merged.getValues().stream().anyMatch(each -> !(each instanceof Constant));
    }

    private static boolean arithmeticOnReceiver(final Arithmetic arithmetic) {
        return onReceiverOnly(arithmetic.getLeft())
                && (arithmetic.getRight() == null || onReceiverOnly(arithmetic.getRight()));
    }
}
