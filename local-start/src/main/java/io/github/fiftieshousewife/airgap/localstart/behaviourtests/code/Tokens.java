package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import com.squareup.javapoet.CodeBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A text a request sends, as code: each token the explorer wrote in place of a value the explore settings give,
 * {@code {given.name}}, or a date relative to the day, {@code {today+1}}, as the generated base class's call that fills
 * it when the test runs, {@code givenValue("name")} or {@code today(1)}, joined to the literal text around it.
 */
public final class Tokens {

    public static final Pattern TOKEN = Pattern.compile("\\{(given\\.[^}]+|today(?:[+-]\\d+)?)}");
    private static final String GIVEN = "given.";
    private static final String TODAY = "today";

    private Tokens() {
    }

    /**
     * The text as a literal, or as literals joined to each token's value.
     *
     * @param coding the method each value goes through, such as {@code encoded}; none if empty
     */
    public static CodeBlock of(final String text, final String coding) {
        final Matcher token = TOKEN.matcher(text);
        final List<CodeBlock> parts = new ArrayList<>();
        int from = 0;
        while (token.find()) {
            addLiteral(parts, text.substring(from, token.start()));
            final CodeBlock value = valueOf(token.group(1));
            parts.add(coding.isEmpty() ? value : CodeBlock.of("$L($L)", coding, value));
            from = token.end();
        }
        if (from < text.length() || parts.isEmpty()) {
            parts.add(Literals.of(text.substring(from)));
        }
        return CodeBlock.join(parts, " + ");
    }

    private static void addLiteral(final List<CodeBlock> parts, final String literal) {
        if (!literal.isEmpty()) {
            parts.add(Literals.of(literal));
        }
    }

    /**
     * The call that fills a token.
     *
     * @param token its name, inside the braces: {@code given.shop}, {@code today-2}
     */
    public static CodeBlock valueOf(final String token) {
        if (token.startsWith(GIVEN)) {
            return CodeBlock.of("givenValue($S)", token.substring(GIVEN.length()));
        }
        final String days = token.substring(TODAY.length()).replace("+", "");
        return CodeBlock.of("today($L)", days.isEmpty() ? "0" : days);
    }
}
