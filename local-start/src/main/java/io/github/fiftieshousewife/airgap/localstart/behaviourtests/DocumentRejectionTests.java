package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.TemplateBody;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Description;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.RowsWritten;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.regex.Pattern;

// The tests of the fields the explorer found an API document lists that the application rejects, alone or beside
// another: each sends its operation's first success's JSON body with those fields added, as the explorer sent them,
// and expects that success again, marked expected to fail with the application's message (see the decision record on
// a field an API document lists that the application rejects)
final class DocumentRejectionTests {

    private static final int MOST_QUOTED = 200;
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private DocumentRejectionTests() {
    }

    // rejection: one of the summary's document_rejections, its fields, those beside and the message
    static Optional<Map<?, ?>> with(final Map<?, ?> behaviour, final Map<?, ?> rejection) {
        final Optional<Map<?, ?>> body = TemplateBody.objectIn(behaviour);
        if (!body.isPresent()) {
            return Optional.empty();
        }
        final Map<Object, Object> request = new LinkedHashMap<>(Values.map(behaviour, "request"));
        final Map<?, ?> fields = Values.map(rejection, "fields");
        final Map<?, ?> beside = Values.map(rejection, "beside");
        final Map<Object, Object> sent = new LinkedHashMap<>(body.get());
        sent.putAll(fields);
        sent.putAll(beside);
        request.put("body", TemplateBody.written(sent));
        final Map<Object, Object> test = new LinkedHashMap<>(behaviour);
        test.put("request", request);
        test.keySet().removeAll(Arrays.asList(RowsAfter.KEY, RowsWritten.KEY));
        named(test, names(fields, beside), String.valueOf(rejection.get("message")));
        return Optional.of(test);
    }

    private static List<String> names(final Map<?, ?> fields, final Map<?, ?> beside) {
        return Stream.concat(fields.keySet().stream(), beside.keySet().stream()).map(String::valueOf)
                .collect(Collectors.toList());
    }

    private static void named(final Map<Object, Object> test, final List<String> names, final String message) {
        final String listed = String.join(" and ", names);
        test.put(BehaviourTests.TEST_NAME, "acceptsABodyWith" + names.stream().map(Description::capitalised)
                .collect(Collectors.joining("And")));
        test.put(BehaviourTests.DISPLAY_NAME, String.format(Locale.ROOT,
                "accepts a body with %s, which the API document lists", listed));
        test.put(DocumentMismatchTests.EXPECTED_TO_FAIL, String.format(Locale.ROOT,
                "the API document lists %s, and the application rejects %s: %s", listed,
                names.size() == 1 ? "it" : "them together", quoted(message)));
    }

    private static String quoted(final String message) {
        final String line = SPACES.matcher(message).replaceAll(" ").trim();
        return line.length() <= MOST_QUOTED ? line : line.substring(0, MOST_QUOTED) + "...";
    }
}
