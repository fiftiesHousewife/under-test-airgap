package io.github.fiftieshousewife.airgap.testbench.behaviourtests.code;

import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The values a login by a mailed code gave the explorer, in the requests a generated test sends: a code that was
 * spent once sent, and a token that ended once the run did. Where the request that sends the code back held one, its
 * test sends {@code {login.code}}, a code asked for when it runs; where any request held a token the application gave,
 * it sends {@code {login.token}}, the token its own login got (see Tokens). TOKENS_GIVEN is the key that lists the
 * tokens the application returned to the explorer.
 */
public final class LoginValues {

    public static final String TOKENS_GIVEN = "tokens_given";
    private static final String CODE = "{code}";

    private LoginValues() {
    }

    /**
     * @param kept the loop's folder
     * @return the login by a mailed code the explorer wrote there (schema/airgap-explore-login.schema.json); empty if
     *     it wrote none
     * @throws IOException if the file can't be read
     */
    public static Map<?, ?> readIn(final File kept) throws IOException {
        final File written = new File(kept, RecordedLogin.FILE);
        return written.isFile() ? Values.object(JsonText.parse(TextFiles.read(written)), written.getName())
                : Collections.emptyMap();
    }

    /**
     * @param behaviours the behaviours the explorer kept
     * @param login the login it wrote, or an empty map
     * @return the behaviours, each request's address and body with the login's code and tokens as tokens
     */
    public static List<?> in(final List<?> behaviours, final Map<?, ?> login) {
        return login.isEmpty() ? behaviours : behaviours.stream().map(each -> replaced((Map<?, ?>) each, login))
                .collect(Collectors.toList());
    }

    private static Map<?, ?> replaced(final Map<?, ?> behaviour, final Map<?, ?> login) {
        final Map<?, ?> request = Values.map(behaviour, "request");
        if (request.isEmpty()) {
            return behaviour;
        }
        final Map<String, Object> written = new LinkedHashMap<>();
        request.forEach((name, value) -> written.put(String.valueOf(name), value));
        final Map<?, ?> validated = Values.map(login, "validated");
        written.put("address", replaced(Values.text(request, "address", ""), Values.text(validated, "address", ""),
                login));
        written.put("body", replaced(Values.text(request, "body", ""), Values.text(validated, "body", ""), login));
        final Map<Object, Object> copy = new LinkedHashMap<>(behaviour);
        copy.put("request", written);
        return copy;
    }

    // The text with each token the login gave as {login.token}, and the code where the template holds {code}
    private static String replaced(final String text, final String template, final Map<?, ?> login) {
        String replaced = text;
        for (final String token : Values.texts(login, TOKENS_GIVEN)) {
            replaced = replaced.replace(token, Tokens.LOGIN_TOKEN);
        }
        final int at = template.indexOf(CODE);
        if (at < 0) {
            return replaced;
        }
        final Pattern sent = Pattern.compile(String.format(Locale.ROOT, "%s[A-Za-z0-9]{%d}(?![A-Za-z0-9])%s",
                Pattern.quote(template.substring(0, at)), Values.number(login, "code_length", 1),
                Pattern.quote(template.substring(at + CODE.length()))));
        return sent.matcher(replaced).replaceAll(Matcher.quoteReplacement(template.replace(CODE, Tokens.LOGIN_CODE)));
    }
}
