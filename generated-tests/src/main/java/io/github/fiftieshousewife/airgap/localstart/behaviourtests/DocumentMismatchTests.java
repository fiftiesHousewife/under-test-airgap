package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.TemplateBody;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Description;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ServerErrorTests;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.RowsWritten;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.web.FormText;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The tests of the faults the explorer found in the API document: for each operation whose document marks a field
// optional that the application needs, a test that sends its first success's JSON body without those
// fields and expects that success again, marked expected to fail with why. Each is in a class of its own beside its
// operation's, PlaceAnOrderDocumentMismatchTest, tagged document-mismatch (see the decision record on a field an API
// document marks optional that the application requires)
final class DocumentMismatchTests {

    static final String EXPECTED_TO_FAIL = ServerErrorTests.EXPECTED_TO_FAIL;
    static final String SUFFIX = "DocumentMismatch";
    private static final int MOST_NAMED = 3;
    private static final Pattern PARAMETER = Pattern.compile("(?i)%7B[^/]*%7D|\\{[^/]*}");

    private DocumentMismatchTests() {
    }

    // kept: the folder of the explorer's log; grouped: each subject's tests, as BehaviourTests groups them, the server
    // errors' classes among them
    static Map<String, List<Map<?, ?>>> of(final File kept, final Map<String, List<Map<?, ?>>> grouped)
            throws IOException {
        final Map<?, ?> summary = summaryIn(new File(kept, Explorer.LOG));
        final List<Map.Entry<String, Map<?, ?>>> made = new ArrayList<>();
        Values.map(summary, "document_mismatches").forEach((route, fields) -> made.addAll(firstOf(String.valueOf(
                route), grouped, behaviour -> without(behaviour, ((List<?>) fields).stream().map(String::valueOf)
                .collect(Collectors.toList())))));
        Values.map(summary, "document_rejections").forEach((route, each) -> ((List<?>) each).forEach(rejection ->
                made.addAll(firstOf(String.valueOf(route), grouped, behaviour -> DocumentRejectionTests.with(
                        behaviour, (Map<?, ?>) rejection)))));
        DocumentRejectionTests.unreadIn(kept).forEach((route, fields) -> made.addAll(firstOf(route, grouped,
                behaviour -> DocumentRejectionTests.without(behaviour, fields))));
        final Map<String, List<Map<?, ?>>> tests = new LinkedHashMap<>();
        made.forEach(test -> tests.computeIfAbsent(test.getKey() + SUFFIX, ignoredNamed -> new ArrayList<>())
                .add(test.getValue()));
        return tests;
    }

    // The test made from the route's first success in each subject that has one, by subject: a server error's class
    // holds no success, so a route met only with a server error has no test
    private static List<Map.Entry<String, Map<?, ?>>> firstOf(final String route,
            final Map<String, List<Map<?, ?>>> grouped, final Function<Map<?, ?>, Optional<Map<?, ?>>> test) {
        final List<Map.Entry<String, Map<?, ?>>> made = new ArrayList<>();
        grouped.forEach((subject, each) -> each.stream().filter(behaviour -> !isOfServerErrors(subject)
                && isOf(route, behaviour)).findFirst()
                .flatMap(test).ifPresent(one -> made.add(new AbstractMap.SimpleImmutableEntry<>(subject, one))));
        return made;
    }

    private static boolean isOfServerErrors(final String subject) {
        return subject.endsWith(ServerErrorTests.SUFFIX);
    }

    // The log's summary; empty if there is no log or no summary
    private static Map<?, ?> summaryIn(final File log) throws IOException {
        if (log.isFile()) {
            for (final String line : TextFiles.read(log).split("\n")) {
                if (line.startsWith("{\"summary\"")) {
                    return Values.map(Values.object(JsonText.parse(line), log.getName()), "summary");
                }
            }
        }
        return Collections.emptyMap();
    }

    private static boolean isOf(final String route, final Map<?, ?> behaviour) {
        final int space = route.indexOf(' ');
        final String address = Values.text(behaviour, "address", "/").split("\\?", 2)[0];
        return route.substring(0, space).equals(Values.text(behaviour, "method", ""))
                && Pattern.matches(template(route.substring(space + 1)), address);
    }

    private static String template(final String path) {
        return String.join("[^/]+", quotedParts(path));
    }

    private static List<String> quotedParts(final String path) {
        return Arrays.stream(PARAMETER.split(path, -1)).map(Pattern::quote).collect(Collectors.toList());
    }

    // The address without the query parameters of the fields' names, as the explorer's check sent it: an application
    // may read a body's field from a query parameter of another name, and its 400 name the body's field
    private static String withoutParameters(final String address, final List<String> fields) {
        final String[] parts = address.split("\\?", 2);
        final List<String> names = fields.stream().map(FormText::encoded).collect(Collectors.toList());
        final String kept = parts.length < 2 ? "" : Arrays.stream(parts[1].split("&"))
                .filter(pair -> !names.contains(pair.split("=", 2)[0])).collect(Collectors.joining("&"));
        return kept.isEmpty() ? parts[0] : parts[0] + "?" + kept;
    }

    // The behaviour's copy whose JSON object body lacks the fields, named for them; none if its body isn't one
    private static Optional<Map<?, ?>> without(final Map<?, ?> behaviour, final List<String> fields) {
        final Optional<Map<?, ?>> body = TemplateBody.objectIn(behaviour);
        if (!body.isPresent() || Collections.disjoint(body.get().keySet(), fields)) {
            return Optional.empty();
        }
        final Map<Object, Object> request = new LinkedHashMap<>(Values.map(behaviour, "request"));
        final Map<Object, Object> sent = new LinkedHashMap<>(body.get());
        fields.forEach(sent::remove);
        request.put("body", TemplateBody.written(sent));
        request.put("address", withoutParameters(String.valueOf(request.get("address")), fields));
        final Map<Object, Object> test = new LinkedHashMap<>(behaviour);
        test.put("request", request);
        test.keySet().removeAll(Arrays.asList(RowsAfter.KEY, RowsWritten.KEY));
        test.put(BehaviourTests.TEST_NAME, nameWithout(fields));
        test.put(BehaviourTests.DISPLAY_NAME, String.format(Locale.ROOT,
                "accepts a body without %s, which the API document marks optional", shortList(fields, " and ")));
        test.put(EXPECTED_TO_FAIL, String.format(Locale.ROOT, "the API document marks %s optional, and the application"
                + " rejects a request without %s", String.join(", ", fields), fields.size() == 1 ? "it" : "them"));
        return Optional.of(test);
    }

    // The test's method name, each field's name as a Java name can hold it, as first-name gives FirstName; past three
    // fields, the first and how many others
    static String nameWithout(final List<String> fields) {
        return "acceptsABodyWithout" + Description.capitalised(shortList(fields, " and "));
    }

    private static String shortList(final List<String> fields, final String and) {
        return fields.size() <= MOST_NAMED ? String.join(and, fields)
                : String.format(Locale.ROOT, "%s%s%d other fields", fields.get(0), and, fields.size() - 1);
    }
}
