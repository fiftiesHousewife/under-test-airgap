package io.github.fiftieshousewife.airgap.testbench.explore.paths.json;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.KnownValues;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.Type;

/**
 * The values of Gson's and Jackson's calls that read a request's JSON: a member read by its name, an item of an
 * array, and the conversions that pass a value on as it is, such as {@code getAsString}. Gson's
 * {@code getAsBoolean} is no conversion: it reads anything but {@code true} as false.
 */
public final class JsonCalls implements KnownValues {

    private static final Set<String> MEMBER_READS = names("get", "has", "path", "getAsJsonArray", "getAsJsonObject");
    private static final Set<String> PARSES = names("parse", "parseString", "readTree", "fromJson", "readValue");
    private static final Set<String> PARSERS = names("com/google/gson/JsonParser", "com/google/gson/Gson",
            "com/fasterxml/jackson/databind/ObjectMapper");
    private static final Set<String> KEYS = names("keySet", "entrySet", "fieldNames");
    private static final Set<String> KEY_READS = names("iterator", "next", "getKey", "stream");
    private static final Set<String> ITEM_READS = names("iterator", "next");
    private static final Set<String> PASSED_ON = names("intValue", "longValue", "booleanValue", "toString",
            "getAsString", "getAsJsonPrimitive", "getAsJsonObject", "trim", "getAsLong", "getAsInt", "getAsBigDecimal",
            "getAsJsonArray", "asText", "asLong", "asInt");

    @Override
    public Optional<Expression> of(final CallOf call) {
        if (isParse(call)) {
            return Optional.of(new ParsedJson(call.getArguments().get(0)));
        }
        return isMemberRead(call) ? Optional.of(read(call)) : onAnyRead(call);
    }

    private static boolean isMemberRead(final CallOf call) {
        return isJson(call.getOwner()) && call.getArguments().size() == 1;
    }

    private static Optional<Expression> onAnyRead(final CallOf call) {
        if (!call.getArguments().isEmpty()) {
            return Optional.empty();
        }
        if (call.getReceiver() instanceof JsonKey) {
            return KEY_READS.contains(call.getName()) ? Optional.of(call.getReceiver()) : Optional.empty();
        }
        return isRead(call.getReceiver()) ? onRead(call.getName(), call.getReceiver()) : Optional.empty();
    }

    private static Optional<Expression> onRead(final String name, final Expression read) {
        if (KEYS.contains(name)) {
            return Optional.of(new JsonKey(read));
        }
        if (ITEM_READS.contains(name)) {
            return Optional.of(read instanceof JsonItem ? read : new JsonItem(read));
        }
        return PASSED_ON.contains(name) ? Optional.of(read) : Optional.empty();
    }

    /**
     * @param owner a class's internal name
     * @return whether it is one of Gson's or Jackson's JSON values
     */
    public static boolean isJson(final String owner) {
        return owner.startsWith("com/google/gson/Json") || owner.startsWith("com/fasterxml/jackson/databind/");
    }

    static boolean isRead(final Expression expression) {
        return expression instanceof JsonRead || expression instanceof JsonItem || expression instanceof ParsedJson;
    }

    private static boolean isParse(final CallOf call) {
        return PARSES.contains(call.getName()) && PARSERS.contains(call.getOwner()) && isText(call);
    }

    // Parsed from text: the request's body as it came, which the first argument holds
    private static boolean isText(final CallOf call) {
        return !call.getArguments().isEmpty()
                && "Ljava/lang/String;".equals(Type.getArgumentTypes(call.getDescriptor())[0].getDescriptor());
    }

    private static Expression read(final CallOf call) {
        final boolean byName = MEMBER_READS.contains(call.getName())
                && Type.getArgumentTypes(call.getDescriptor())[0].getSort() == Type.OBJECT;
        if (byName) {
            return new JsonRead(call.getArguments().get(0), call.getReceiver(), "has".equals(call.getName()));
        }
        return "get".equals(call.getName()) ? new JsonItem(call.getReceiver()) : call;
    }

    private static Set<String> names(final String... names) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(names)));
    }
}
