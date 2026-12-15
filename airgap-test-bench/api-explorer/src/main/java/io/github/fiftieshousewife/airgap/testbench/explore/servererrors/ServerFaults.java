package io.github.fiftieshousewife.airgap.testbench.explore.servererrors;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Page;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Why each request the explorer sends got a server error, from the exception the agent kept for it: the id each
 * request is sent with, and, for a server error, the first exception it met sorted into a cause by the rules in
 * {@code server-error-causes.json}, the first that matches deciding. A cause the explorer can act on reads as the 400
 * the application should have responded with, so the corrections a 400 makes follow: each lookup that found no row is
 * trusted, a value is struck off, or a field is sent every time.
 */
public final class ServerFaults {

    public static final String ID_HEADER = "X-Airgap-Request";

    static final String RULES_FILE = "server-error-causes.json";
    private static final String OWN_FAULT = "the application's own fault";
    private static final int NOT_FOUND = 404;

    private final ThrownExceptions thrown;
    private final List<CauseRule> rules;
    private final Set<String> tablesMadeWithSql = new HashSet<>();
    private Map<String, String> bodySent = Collections.emptyMap();
    private int sent;

    /**
     * @param folder where the agent's report is
     * @throws IOException if the agent's record or the rules can't be read
     */
    public ServerFaults(final File folder) throws IOException {
        this.thrown = new ThrownExceptions(folder);
        this.rules = readRules();
    }

    /**
     * @param sent a request
     * @return the request without the id it was sent with, so it gets a new one when it is sent again
     */
    public static Sent withoutId(final Sent sent) {
        final Map<String, String> headers = new LinkedHashMap<>(sent.getHeaders());
        headers.remove(ID_HEADER);
        return sent.toBuilder().headers(headers).build();
    }

    /** @return the tables the explorer made or set rows in with SQL, so far; a request reading one met them */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "The run's row makers note their tables in it")
    public Set<String> madeWithSql() {
        return tablesMadeWithSql;
    }

    /** @return the id the next request is sent with */
    public String nextId() {
        return String.valueOf(++sent);
    }

    /**
     * @param body the values the next request is sent
     * @return the id it is sent with
     */
    public String nextId(final Map<String, String> body) {
        bodySent = new LinkedHashMap<>(body);
        return nextId();
    }

    /** @return the id the last request was sent with */
    public String lastId() {
        return String.valueOf(sent);
    }

    /** @return the values the last request a create sent was sent */
    public Map<String, String> lastBody() {
        return Collections.unmodifiableMap(bodySent);
    }

    /**
     * @return the first exception the last request met, if the agent kept one
     * @throws IOException if the agent's record can't be read
     */
    public Optional<Fault> lastThrown() throws IOException {
        return thrown.of(String.valueOf(sent)).map(Thrown::getFault);
    }

    /**
     * @param page the response to the last request
     * @param route the route sent
     * @param values the values it was sent
     * @return the page, with the exception its request met and the cause, if it is a server error the agent kept one
     *     for; a 404 marked if its request met one; any other 4xx with the exception it met shown, read as it was;
     *     each with the id it was sent with
     * @throws IOException if the agent's record can't be read
     */
    public Page read(final Page page, final Route route, final Map<String, String> values) throws IOException {
        final Page sentWith = page.withRequestId(String.valueOf(sent));
        if (page.getStatus() == NOT_FOUND) {
            return thrown.of(String.valueOf(sent)).isPresent() ? sentWith.metAnException() : sentWith;
        }
        final Optional<Thrown> met = page.getStatus() / 100 == 2 ? Optional.empty() : thrown.of(String.valueOf(sent));
        return met.map(each -> page.getStatus() / 100 == 5 ? sorted(sentWith, each,
                new Sending(route.getFields().keySet(), values)) : sentWith.threw(each.getShown(), ""))
                .orElse(sentWith);
    }

    private Page sorted(final Page page, final Thrown met, final Sending sending) {
        final Optional<CauseRule> rule = rules.stream().filter(each -> each.matches(met, sending)).findFirst();
        final List<Map<String, String>> entries = rule.map(each -> each.entries(met, sending))
                .orElse(Collections.emptyList());
        return page.threw(String.format(Locale.ROOT, "%s (%s)", met.getShown(),
                rule.map(CauseRule::getCause).orElse(OWN_FAULT)),
                entries.isEmpty() ? "" : JsonWriting.of(Collections.singletonMap("errors", entries)));
    }

    private static List<CauseRule> readRules() throws IOException {
        try (InputStream in = ServerFaults.class.getResourceAsStream(RULES_FILE)) {
            if (in == null) {
                throw new IOException(String.format(Locale.ROOT, "the loop's own %s is missing from its jar",
                        RULES_FILE));
            }
            final Map<?, ?> read = (Map<?, ?>) JsonText.parse(new Scanner(in, "UTF-8").useDelimiter("\\A").next());
            return Values.list(read, "rules").stream().map(rule -> (Map<?, ?>) rule).map(rule -> CauseRule.builder()
                    .cause(Values.text(rule, "cause", "")).exceptions(new HashSet<>(Values.texts(rule, "exceptions")))
                    .message((String) rule.get("message")).act(Values.text(rule, "act", "report")).build())
                    .collect(Collectors.toList());
        }
    }
}
