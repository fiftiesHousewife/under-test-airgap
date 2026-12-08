package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import com.squareup.javapoet.CodeBlock;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A request as RestAssured sends it, {@code get("/offices/{officeId}", encoded(givenValue("officeId")))}: each token
 * in its address as a path parameter, filled when the test runs and encoded, and any other brace encoded, so
 * RestAssured doesn't take it for one; and where it ended, if not where it was sent.
 */
public final class Sending {

    private static final Set<String> SHORT = new HashSet<>(Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH",
            "HEAD", "OPTIONS"));
    private static final Pattern SLASHES = Pattern.compile("/{2,}");
    private static final String GIVEN = "given.";

    private Sending() {
    }

    /**
     * The call that sends it.
     *
     * @param address from the application's root, with the explorer's tokens
     */
    public static CodeBlock of(final String method, final String address) {
        final Matcher token = Tokens.TOKEN.matcher(address);
        final StringBuilder path = new StringBuilder();
        final List<CodeBlock> arguments = new ArrayList<>();
        int from = 0;
        while (token.find()) {
            path.append(braceless(address.substring(from, token.start()))).append('{')
                    .append(token.group(1).startsWith(GIVEN) ? token.group(1).substring(GIVEN.length()) : "today")
                    .append('}');
            final CodeBlock value = Tokens.valueOf(token.group(1));
            arguments.add(token.group(1).startsWith(GIVEN) ? CodeBlock.of("encoded($L)", value) : value);
            from = token.end();
        }
        arguments.add(0, Literals.of(path.append(braceless(address.substring(from))).toString()));
        final CodeBlock sent = CodeBlock.join(arguments, ", ");
        return SHORT.contains(method) ? CodeBlock.of("$L($L)", method.toLowerCase(Locale.ROOT), sent)
                : CodeBlock.of("request($S, $L)", method, sent);
    }

    /**
     * Where a request ended, as the generated Redirects writes it, if that isn't the address it was sent to, any value
     * in its tokens.
     */
    public static Optional<String> endedElsewhere(final String address, final String endedAt) {
        final String sent = Arrays.stream(Tokens.TOKEN.split(plain(address), -1)).map(Pattern::quote)
                .collect(Collectors.joining("[^/?&]*"));
        final String ended = plain(endedAt);
        return Pattern.compile(sent).matcher(ended).matches() ? Optional.empty() : Optional.of(ended);
    }

    private static String braceless(final String text) {
        return text.replace("{", "%7B").replace("}", "%7D");
    }

    // Its slashes single, and its query decoded
    static String plain(final String address) {
        final int query = address.indexOf('?');
        return query < 0 ? singleSlashed(address)
                : singleSlashed(address.substring(0, query)) + decoded(address.substring(query));
    }

    private static String singleSlashed(final String path) {
        return SLASHES.matcher(path).replaceAll("/");
    }

    private static String decoded(final String query) {
        try {
            return URLDecoder.decode(query, "UTF-8");
        } catch (UnsupportedEncodingException never) {
            throw new IllegalStateException(never);
        }
    }
}
