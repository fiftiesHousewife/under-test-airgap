package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The values an operation's prose gives a parameter, for one its schema gives none: each written as name=value in its
// description or summary, as an example request (orders/template?storeId=2) or a word in backticks (command=`undo`)
// writes it, without the stop that ends a sentence. Many APIs list a parameter's accepted values only there, and any
// other value is rejected, so the explorer could never get past it.
final class ProseValues {

    private static final String VALUE = "\\s*=\\s*[`'\"]?([\\w.,:-]+)";
    private static final Pattern TRAILING_STOPS = Pattern.compile("[.,:]+$");

    private ProseValues() {
    }

    // The operation's description and summary, and each response's description, as one names the request it
    // responds to (scheduler?command=start)
    static String proseOf(final Map<?, ?> operation) {
        final StringBuilder prose = new StringBuilder(Nodes.text(operation, "description")).append('\n')
                .append(Nodes.text(operation, "summary"));
        Nodes.map(operation, "responses").values().forEach(response -> prose.append('\n')
                .append(Nodes.text(response, "description")));
        return prose.toString();
    }

    static String of(final String prose, final String name) {
        return all(prose, name).stream().findFirst().orElse("");
    }

    static List<String> all(final String prose, final String name) {
        final Set<String> values = new LinkedHashSet<>();
        if (!name.isEmpty()) {
            final Matcher value = Pattern.compile("(?<![\\w.])" + Pattern.quote(name) + VALUE).matcher(prose);
            while (value.find()) {
                values.add(TRAILING_STOPS.matcher(value.group(1)).replaceAll(""));
            }
        }
        return new ArrayList<>(values);
    }
}
