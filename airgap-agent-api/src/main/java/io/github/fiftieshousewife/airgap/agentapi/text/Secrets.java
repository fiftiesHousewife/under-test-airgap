package io.github.fiftieshousewife.airgap.agentapi.text;

import java.util.regex.Pattern;

/**
 * Text with the credentials in it replaced by {@link #HIDDEN}, for a report or a log. By name, as Spring Boot's
 * Actuator and OpenTelemetry hide them: the user name and password of a URL, and the value of a query parameter,
 * property, JSON field or command-line argument whose name holds a word such as password, secret or token. By
 * shape, as secret scanners such as gitleaks find them: a JSON Web Token, an AWS access key id, a GitHub or Slack
 * token, a private key. It can't find every secret, so a report is still to be kept as confidential.
 * The loop uses it from the shared module; the agent's jar has this one class of that module inside it.
 */
public final class Secrets {

    public static final String HIDDEN = "***";

    private static final String NAME = "[\\w.\\-]{0,40}(?:passw(?:or)?d|pwd|secret|token|api[-_.]?key|access[-_.]?key"
            + "|private[-_.]?key|credential|authorization|signature|\\bsig\\b)[\\w.\\-]{0,40}";
    private static final String VALUE = "(?:(?:Bearer|Basic)\\s+)?[^\\s&;,\"'}]+";
    private static final Pattern USER_INFO = Pattern.compile("(?<=://)[^/?#@\\s]*@");
    private static final Pattern NAMED = Pattern.compile("(?i)(" + NAME + "\"?\\s*[=:]\\s*\"?)" + VALUE);
    private static final Pattern ARGUMENT = Pattern.compile("(?i)(--?" + NAME + "\\s+)[^\\s-]\\S*");
    private static final Pattern SCHEME = Pattern.compile("(?i)\\b((?:Bearer|Basic)\\s+)[\\w.~+/=\\-]{8,}");
    private static final Pattern SHAPED = Pattern.compile("\\beyJ[\\w\\-]{8,}\\.[\\w\\-]{8,}\\.[\\w\\-]*"
            + "|\\b(?:AKIA|ASIA)[0-9A-Z]{16}\\b|\\bgh[pousr]_[A-Za-z0-9]{36,}|\\bxox[baprs]-[A-Za-z0-9\\-]{10,}"
            + "|-----BEGIN [A-Z ]*PRIVATE KEY-----[^-]*");

    private Secrets() {
    }

    /**
     * @param text a URL, a command line, a query string or a request's body, or {@code null}
     * @return the text without its credentials, or {@code null} for none
     */
    public static String removedFrom(final String text) {
        if (text == null) {
            return null;
        }
        final String named = NAMED.matcher(USER_INFO.matcher(text).replaceAll("")).replaceAll("$1" + HIDDEN);
        final String argued = ARGUMENT.matcher(named).replaceAll("$1" + HIDDEN);
        return SHAPED.matcher(SCHEME.matcher(argued).replaceAll("$1" + HIDDEN)).replaceAll(HIDDEN);
    }
}
