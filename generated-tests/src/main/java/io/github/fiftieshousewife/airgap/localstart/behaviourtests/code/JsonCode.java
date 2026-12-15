package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A JSON object a request sends, as the generated Json's calls that write it, field by field:
 * {@code json(field("name", "Ann"), field("items", array(1, 2)))}. None if those calls wouldn't write the text byte for
 * byte as it was sent, with spaces between values, say, or a character escaped otherwise, or a field twice, so the
 * test sends that text as it is.
 */
public final class JsonCode {

    private static final Pattern INTEGER = Pattern.compile("-?(?:0|[1-9]\\d{0,17})");
    private static final Pattern LITERAL = Pattern.compile("true|false|null");
    private static final String SPECIAL = "\"\\\b\f\n\r\t";
    private static final String ESCAPES = "\"\\bfnrt";

    private JsonCode() {
    }

    /**
     * The calls that write the body.
     *
     * @param json the generated Json class, whose methods the test imports statically
     */
    public static Optional<CodeBlock> of(final String body, final ClassName json) {
        try {
            final Object tree = JsonTree.of(body);
            return tree instanceof Map && body.equals(text(tree))
                    ? Optional.of(CodeBlock.of("$T.json($L)", json, fields((Map<?, ?>) tree, json)))
                    : Optional.empty();
        } catch (IllegalArgumentException | IndexOutOfBoundsException notJson) {
            return Optional.empty();
        }
    }

    // Each on a line of its own, indented below the call they are in
    private static CodeBlock fields(final Map<?, ?> fields, final ClassName json) {
        return CodeBlock.of("$>$>\n$L$<$<", CodeBlock.join(fields.entrySet().stream().map(field -> CodeBlock.of(
                "$T.field($S, $L)", json, field.getKey(), code(field.getValue(), json))).collect(Collectors.toList()),
                ",\n"));
    }

    private static CodeBlock code(final Object value, final ClassName json) {
        if (value instanceof Map) {
            return CodeBlock.of("$T.object($L)", json, fields((Map<?, ?>) value, json));
        }
        if (value instanceof List) {
            return CodeBlock.of("$T.array($L)", json, CodeBlock.join(((List<?>) value).stream()
                    .map(each -> code(each, json)).collect(Collectors.toList()), ", "));
        }
        return value instanceof String ? Tokens.of((String) value, "") : bare(((BareValue) value).sent(), json);
    }

    // An integer as a Java literal, a long marked as one; a token as the value that fills it; true, false and null as
    // they are; any other number as its text, so 1.50 isn't sent as 1.5
    private static CodeBlock bare(final String sent, final ClassName json) {
        if (INTEGER.matcher(sent).matches()) {
            final long number = Long.parseLong(sent);
            return CodeBlock.of(number == (int) number ? "$L" : "$LL", sent);
        }
        if (Tokens.TOKEN.matcher(sent).matches()) {
            return CodeBlock.of("$T.unquoted($L)", json, Tokens.valueOf(sent.substring(1, sent.length() - 1)));
        }
        return LITERAL.matcher(sent).matches() ? CodeBlock.of(sent) : CodeBlock.of("$T.unquoted($S)", json, sent);
    }

    // The text the generated Json writes for a value
    private static String text(final Object value) {
        if (value instanceof Map) {
            return ((Map<?, ?>) value).entrySet().stream().map(field -> quoted(String.valueOf(field.getKey())) + ":"
                    + text(field.getValue())).collect(Collectors.joining(",", "{", "}"));
        }
        if (value instanceof List) {
            return ((List<?>) value).stream().map(JsonCode::text).collect(Collectors.joining(",", "[", "]"));
        }
        return value instanceof String ? quoted((String) value) : ((BareValue) value).sent();
    }

    // As the generated Json quotes text: a quote, a backslash and the usual controls escaped by letter, any other
    // control as its code
    static String quoted(final String text) {
        return text.chars().mapToObj(character -> escaped((char) character))
                .collect(Collectors.joining("", "\"", "\""));
    }

    private static String escaped(final char character) {
        final int known = SPECIAL.indexOf(character);
        if (known < 0) {
            return character >= ' ' ? String.valueOf(character)
                    : String.format(Locale.ROOT, "\\u%04x", (int) character);
        }
        return "\\" + ESCAPES.charAt(known);
    }
}
