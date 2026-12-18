package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.agentapi.text.SecretNames;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Page;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.MadeWithSql;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.Rejections;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;
import lombok.Builder;
import lombok.Getter;

// One request the explorer sent and what the application did with it: the method, the address, the values it gave
// (those that are the explore settings' own, such as a login's, named but never written, since a replay takes them from
// the settings again), the status, the address it ended at, the SQL it sent for the first time since it started, the
// tables it read and wrote, and the data it met in those it read (see TableUse); what it was for, its group and
// operation (see Subjects), and the field a 4xx response named, if any, for naming its test; and the request as it was
// sent, for a test to send again (see RequestSent), which behaviours written before it was kept lack. A session id
// written into an address is left out. A person approves a start's behaviours, and a replay sends each again and
// compares what the application responded. The explorer's log shows its values with a secret's and the settings' own
// withheld, as ~withheld.
@Builder(toBuilder = true)
@Getter
final class Behaviour {

    static final String WITHHELD = "~withheld";
    private static final Pattern SESSION = Pattern.compile(";jsessionid=[^?#/]*", Pattern.CASE_INSENSITIVE);

    private final String method;
    private final String address;
    @Builder.Default
    private final Map<String, String> values = Collections.emptyMap();
    @Builder.Default
    private final List<String> given = Collections.emptyList();
    private final int status;
    private final String endedAt;
    @Builder.Default
    private final List<String> statements = Collections.emptyList();
    @Builder.Default
    private final List<String> reads = Collections.emptyList();
    @Builder.Default
    private final List<String> writes = Collections.emptyList();
    @Builder.Default
    private final List<String> data = Collections.emptyList();
    @Builder.Default
    private final String group = "";
    @Builder.Default
    private final String operation = "";
    @Builder.Default
    private final String reason = "";
    private final RequestSent request;
    private final boolean cookieSet;

    // What was sent: the route and its values, those that are the settings' own only named, and the request as it was
    // sent, with a token for each of those (see ValueTokens, RequestSent)
    static Behaviour sent(final Route route, final Map<String, String> values, final ValueTokens tokens)
            throws IOException {
        final Map<String, String> written = new LinkedHashMap<>(values);
        final Map<String, String> tokened = new LinkedHashMap<>(values);
        final List<String> given = new ArrayList<>();
        values.forEach((name, value) -> {
            Optional.ofNullable(tokens.tokenFor(name, value)).ifPresent(token -> tokened.put(name, token));
            if (tokens.isGiven(name, value)) {
                given.add(name);
                written.remove(name);
            }
        });
        return builder().method(route.getMethod()).address(Urls.shown(plain(route.getUrl().getFile()))).values(written)
                .given(given).request(RequestSent.of(Requests.of(route, tokened))
                        .typedAs(Requests.of(route, values).getBody(), values, tokened)).build();
    }

    // With the request as it was made elsewhere, as a create's try is (see CreatesRun), the values the settings give
    // written as their tokens, and without the id it was sent with
    Behaviour madeAs(final Sent sent, final Map<String, String> tokens) {
        return toBuilder().request(RequestSent.of(ServerFaults.withoutId(sent)).tokened(tokens)).build();
    }

    // sent: the statements the request made the application send for the first time; used, the tables it read and
    // wrote
    Behaviour answered(final Page page, final List<String> sent, final TableUse used) {
        return toBuilder().status(page.getStatus()).endedAt(plain(page.getUrl().getFile())).statements(sent)
                .reads(new ArrayList<>(used.getReads())).writes(new ArrayList<>(used.getWrites()))
                .data(new ArrayList<>(used.getData())).cookieSet(page.isCookieSet())
                .reason(reasonFor(page)).build();
    }

    // Why it wasn't a success: the field a 4xx names, or the exception a server error met and its cause, if the
    // agent kept one
    private static String reasonFor(final Page page) {
        if (page.getStatus() / 100 == 5) {
            return page.getThrown() == null ? "" : page.getThrown();
        }
        return page.getStatus() / 100 == 4 ? Rejections.firstNamed(page.getBody()) : "";
    }

    // A server error that met a row the explorer made or set with SQL says so, and gets no test (ServerErrorTests)
    Behaviour readingRowsOf(final MadeWithSql madeWithSql) {
        final Optional<String> met = madeWithSql.firstMet(reads, values.values());
        return status / 100 == 5 && met.isPresent() ? toBuilder().reason(String.format(Locale.ROOT,
                "%s; it read %s, where the explorer made rows with SQL", reason, met.get())).build() : this;
    }

    // The address without a session id a server wrote into it (";jsessionid=..."), which differs on every start
    static String plain(final String address) {
        return SESSION.matcher(address).replaceAll("");
    }

    // The values to send again: those written, and those the settings give
    Map<String, String> valuesWith(final Map<String, String> settings) {
        final Map<String, String> all = new LinkedHashMap<>(values);
        given.forEach(name -> all.put(name, settings.getOrDefault(name, "")));
        return all;
    }

    // How this answer differs from the approved one, or null if it doesn't: the SQL compared in any order
    String differenceFrom(final Behaviour approved) {
        final List<String> said = new ArrayList<>();
        if (status != approved.status) {
            said.add("status " + status + ", approved " + approved.status);
        }
        if (!endedAt.equals(approved.endedAt)) {
            said.add("ended at " + endedAt + ", approved " + approved.endedAt);
        }
        if (!new TreeSet<>(statements).equals(new TreeSet<>(approved.statements))) {
            said.add("sent " + statements + ", approved " + approved.statements);
        }
        return said.isEmpty() ? null : method + " " + address + ": " + String.join("; ", said);
    }

    Map<String, String> shownValues() {
        final Map<String, String> shown = new LinkedHashMap<>();
        values.forEach((name, value) -> shown.put(name, SecretNames.named(name) ? WITHHELD : value));
        given.forEach(name -> shown.put(name, WITHHELD));
        return shown;
    }
}
