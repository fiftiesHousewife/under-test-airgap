package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.FieldNames;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Value;

// One rule of server-error-causes.json: the exceptions it matches, what their messages must hold too, the cause, and
// the error entries it reads as, for the corrections a 400 makes (see the schema's act)
@Value
@Builder
class CauseRule {

    private static final int SHORTEST_VALUE = 3;
    private static final Pattern WORDS = Pattern.compile("[^\\w.]+");
    private static final Pattern BY_ZERO = Pattern.compile(
            "division by zero|divide by zero|divisor is equal to zero|/ by zero", Pattern.CASE_INSENSITIVE);

    String cause;
    Set<String> exceptions;
    String message;
    String act;

    boolean matches(final Thrown thrown, final Sending sending) {
        return thrown.getClasses().stream().anyMatch(exceptions::contains)
                && (message == null || holds(thrown, sending));
    }

    // Whether the message, or a cause's, holds what the rule's message says: a division by zero, as databases and the
    // JVM write it, or a field's name or value
    private boolean holds(final Thrown thrown, final Sending sending) {
        return "divides-by-zero".equals(message) ? BY_ZERO.matcher(thrown.getText()).find()
                : !held(thrown, sending).isEmpty();
    }

    // The error entries the exception reads as: one naming no field, so each lookup that found no row is trusted; one
    // for each field whose value the message holds; or one for each field it names that wasn't sent
    List<Map<String, String>> entries(final Thrown thrown, final Sending sending) {
        switch (act) {
            case "trust-missing-rows":
                return Collections.singletonList(Collections.singletonMap("message", thrown.getText()));
            case "strike-the-value":
            case "send-the-field":
                return held(thrown, sending).stream().map(name -> entry(name, sending.getSent().getOrDefault(name, "")))
                        .collect(Collectors.toList());
            default:
                return Collections.emptyList();
        }
    }

    private static Map<String, String> entry(final String field, final String value) {
        final Map<String, String> entry = new LinkedHashMap<>();
        entry.put("field", field);
        entry.put("value", value);
        return entry;
    }

    // The fields the message holds as the rule's message says
    private Set<String> held(final Thrown thrown, final Sending sending) {
        return "names-a-field".equals(message) || "send-the-field".equals(act) ? named(thrown, sending)
                : valuesIn(thrown, sending.getSent(), "holds-a-made-value".equals(message));
    }

    // The fields the route takes, not sent, that the message names as whole words
    private static Set<String> named(final Thrown thrown, final Sending sending) {
        final Set<String> words = new HashSet<>(Arrays.asList(WORDS.split(thrown.getText())));
        return sending.getFields().stream().filter(name -> !sending.getSent().containsKey(name) && words.contains(name))
                .collect(Collectors.toSet());
    }

    // The fields whose value sent, of three characters or more, and made up by the explorer if madeOnly, it holds
    private static Set<String> valuesIn(final Thrown thrown, final Map<String, String> sent, final boolean madeOnly) {
        return sent.entrySet().stream().filter(each -> each.getValue().length() >= SHORTEST_VALUE
                && thrown.getText().contains(each.getValue()) && (!madeOnly || FieldNames.isEdge(each.getValue())))
                .map(Map.Entry::getKey).collect(Collectors.toSet());
    }
}
