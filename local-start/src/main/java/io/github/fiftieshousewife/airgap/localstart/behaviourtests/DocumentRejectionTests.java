package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.TemplateBody;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Description;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ServerErrorTests;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.RowsWritten;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The tests of the fields the explorer found an API document lists that the application rejects, alone or beside
// another: each sends its operation's first success's JSON body with those fields added, as the explorer sent them,
// and expects that success again, marked expected to fail with the application's message (see the decision record on
// a field an API document lists that the application rejects). And of the fields an operation's description gives as
// mandatory that its schema doesn't list and nothing reads: each sends its first success, which lacked them, expecting
// the 4xx the description promises, marked expected to fail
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

    // Each create's fields its description gives as mandatory that nothing reads, from the creates' results
    static Map<String, List<String>> unreadIn(final File kept) throws IOException {
        final File results = new File(kept, CreateResults.FILE);
        final Map<String, List<String>> unread = new LinkedHashMap<>();
        if (results.isFile()) {
            Arrays.stream(TextFiles.read(results).split("\n")).filter(line -> line.contains("\"unread_mandatory\""))
                    .map(line -> Values.object(JsonText.parse(line), results.getName())).forEach(line -> unread.put(
                            Values.text(line, "create", ""), Values.list(line, "unread_mandatory").stream()
                                    .map(String::valueOf).collect(Collectors.toList())));
        }
        return unread;
    }

    // The first success sent again as it was, expecting the 4xx a request without the fields should get
    static Optional<Map<?, ?>> without(final Map<?, ?> behaviour, final List<String> fields) {
        final String listed = String.join(" and ", fields);
        final Map<Object, Object> test = new LinkedHashMap<>(behaviour);
        test.keySet().removeAll(Arrays.asList(RowsAfter.KEY, RowsWritten.KEY));
        test.put(BehaviourTests.TEST_NAME, "rejectsABodyWithout" + fields.stream().map(Description::capitalised)
                .collect(Collectors.joining("And")));
        test.put(BehaviourTests.DISPLAY_NAME, String.format(Locale.ROOT,
                "rejects a body without %s, which the API document's description gives as mandatory", listed));
        test.put(ServerErrorTests.EXPECTED_STATUS, "4xx");
        test.put(DocumentMismatchTests.EXPECTED_TO_FAIL, String.format(Locale.ROOT, "the API document's description"
                + " gives %s as mandatory, its schema doesn't list %s, and the application doesn't read %s", listed,
                fields.size() == 1 ? "it" : "them", fields.size() == 1 ? "it" : "them"));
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
