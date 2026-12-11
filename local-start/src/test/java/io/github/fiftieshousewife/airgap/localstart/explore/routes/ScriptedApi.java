package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;

// An API that responds as a recorded one did, with no application running: an operation from a case's document in api-
// cases, and a server written in the test that picks, for what each try sends, the recorded response the real
// application gave. The rows the server looks a field's value up in are offered to the explorer as the endpoint-to-SQL
// mapping offers them: once a try has sent a unique value marker in the field. Sends tries until one gets a 2xx, and
// lists each try's status and error code.
final class ScriptedApi {

    private static final URL BASE = localAddress();
    private static final Pattern CODE = Pattern.compile("\"userMessageGlobalisationCode\":\"([^\"]+)\"");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");
    private final Route route;
    private final Map<String, List<String>> rowsLookedUp;
    private final Set<String> mapped;
    private final Candidates candidates;

    ScriptedApi(final String operation) throws IOException {
        route = routeOf(operation);
        rowsLookedUp = new HashMap<>();
        mapped = new HashSet<>();
        candidates = new Candidates(Collections.emptyMap(), ignoredName -> Optional.empty(),
                (endpoint, field) -> Optional.ofNullable(mapped.contains(endpoint + " " + field)
                        ? rowsLookedUp.get(field) : null));
    }

    // Another operation of the same application, explored by the same explorer, which looks up the same rows
    private ScriptedApi(final String operation, final ScriptedApi before) throws IOException {
        route = routeOf(operation);
        rowsLookedUp = before.rowsLookedUp;
        mapped = before.mapped;
        candidates = before.candidates;
    }

    ScriptedApi then(final String operation) throws IOException {
        return new ScriptedApi(operation, this);
    }

    private static Route routeOf(final String operation) throws IOException {
        return Requests.of(ApiDocument.operations(resource(operation + ".openapi.json"), BASE).get(0),
                Collections.emptySet());
    }

    // The recorded response, each placeholder, such as {{parentId}}, holding the value sent in that field
    static Page recorded(final int status, final String name, final Map<String, String> sent) {
        return new Page(BASE, status, PLACEHOLDER.matcher(resource(name + ".json"))
                .replaceAll(found -> Matcher.quoteReplacement(sent.getOrDefault(found.group(1), ""))));
    }

    static Page created(final String body) {
        return new Page(BASE, 201, body);
    }

    // A server that responds with the first rule's recorded response whose test the sent values meet, else with the
    // created one, as an application checks a request's fields in turn
    static Function<Map<String, String>, Page> server(final String created, final Rule... rules) {
        return sent -> Arrays.stream(rules).filter(rule -> rule.getTest().test(sent)).findFirst()
                .map(rule -> recorded(rule.getStatus(), rule.getRecorded(), sent)).orElseGet(() -> created(created));
    }

    // The body a try sending these values sends, as the route now builds it
    String bodySent(final Map<String, String> sent) {
        try {
            return Requests.of(route, sent).getBody();
        } catch (IOException wrong) {
            throw new UncheckedIOException(wrong);
        }
    }

    // Notes that the server looks the field's value up in rows holding these values
    void lookedUp(final String field, final String... rows) {
        rowsLookedUp.put(field, new ArrayList<>(Arrays.asList(rows)));
    }

    // Notes a row an insert made, whose key the field's lookup finds from now on, newest first
    void inserted(final String field, final String key) {
        rowsLookedUp.computeIfAbsent(field, ignoredName -> new ArrayList<>()).add(0, key);
    }

    List<String> triesUntilA2xx(final Function<Map<String, String>, Page> server, final int most) {
        final List<String> outcomes = new ArrayList<>();
        for (int at = 0; at < most && outcomes.stream().noneMatch(each -> each.startsWith("2")); at++) {
            final Map<String, String> sent = candidates.forTry(route);
            final Page page = server.apply(sent);
            sent.forEach((name, value) -> mapped.addAll(UniqueValueMarkers.isMarker(value)
                    ? Collections.singleton(route.key() + " " + name) : Collections.emptySet()));
            candidates.correctionsIn(route, page, sent);
            candidates.harvest(route, page, Collections.emptyList());
            route.tried(0, page.getStatus());
            outcomes.add(outcome(page));
        }
        return outcomes;
    }

    private static String outcome(final Page page) {
        return page.getStatus() + " " + CODE.matcher(page.getBody()).results().map(found -> found.group(1))
                .reduce("", (ignoredEarlier, later) -> later);
    }

    private static URL localAddress() {
        try {
            return Urls.of("http://localhost:8080/");
        } catch (MalformedURLException wrong) {
            throw new IllegalStateException(wrong);
        }
    }

    private static String resource(final String name) {
        try (InputStream in = ScriptedApi.class.getResourceAsStream("api-cases/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException missing) {
            throw new IllegalStateException(name, missing);
        }
    }

    // One check a scripted server makes of what a try sent: when the predicate holds, the server responds with the
    // status and the recorded body
    @Value
    static class Rule {

        Predicate<Map<String, String>> test;
        int status;
        String recorded;
    }
}
