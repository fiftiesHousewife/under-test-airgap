package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// An address as a page's template writes it, made plain: a JSP's ${pageContext.request.contextPath} before it dropped,
// a Thymeleaf link @{/owners/new} unwrapped and its (id=...) parameters left off, and an expression in its query left
// as an empty value, so the field is still sent: ${id}, *{id} and Thymeleaf's __${id}__ alike. One whose path still
// holds an expression the page fills in as it is rendered (${...}, __...__, {id}) is no address: only the rendered
// page knows it. Null for that.
final class Templates {

    private static final Pattern LEADING = Pattern.compile("^\\$\\{[^}]*}\\s*");
    private static final Pattern THYMELEAF = Pattern.compile("^@\\{([^(]*)(?:\\(.*\\))?}$");
    private static final Pattern UNFILLED = Pattern.compile("\\$\\{|__|[*#]\\{|[{}]");
    private static final Pattern IN_A_VALUE = Pattern.compile("[$#*@]\\{|\\{\\{|<");
    private static final Pattern QUERY_EXPRESSION = Pattern.compile("=(?:__)?[$*#]\\{[^}]*}(?:__)?");

    private Templates() {
    }

    // A field's value as a page's source gives it: empty if a template fills it in as the page is rendered (${csrf},
    // <%= id %>, {{token}}), so the rendered page's value takes its place
    static String value(final String given) {
        return IN_A_VALUE.matcher(given).find() ? "" : given;
    }

    static String plain(final String address) {
        final String text = LEADING.matcher(address.trim()).replaceFirst("");
        final Matcher link = THYMELEAF.matcher(text);
        final String unwrapped = link.matches() ? link.group(1) : text;
        final int query = unwrapped.indexOf('?');
        final String path = query < 0 ? unwrapped : unwrapped.substring(0, query);
        if (UNFILLED.matcher(path).find()) {
            return null;
        }
        return query < 0 ? path : path + QUERY_EXPRESSION.matcher(unwrapped.substring(query)).replaceAll("=");
    }
}
