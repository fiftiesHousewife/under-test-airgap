package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import lombok.Builder;
import lombok.Getter;

// One request the explorer sent and what the application did with it: the method, the address, the values it gave
// (those that are the explore settings' own, such as a login's, named but never written, since a replay takes them
// from the settings again), the status, the address it ended at, and the SQL it sent for the first time since it
// started; what it was for, its group and operation (see Subjects), and the field a 4xx response named, if any, for
// naming its test; and the request as it was sent, for a test to send again (see RequestSent), which behaviours
// written before it was kept lack. A session id written into an address is left out. A person approves a start's
// behaviours, and a replay sends each again and compares what the application responded.
@Builder(toBuilder = true)
@Getter
final class Behaviour {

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
    private final String group = "";
    @Builder.Default
    private final String operation = "";
    @Builder.Default
    private final String reason = "";
    private final RequestSent request;

    // What was sent: the route and its values, those that are the settings' own only named, and the request as it was
    // sent, with a token for each of those (see RequestSent)
    static Behaviour sent(final Route route, final Map<String, String> values, final Map<String, String> settings)
            throws IOException {
        final Map<String, String> written = new LinkedHashMap<>(values);
        final Map<String, String> tokened = new LinkedHashMap<>(values);
        final Map<String, String> given = new LinkedHashMap<>();
        values.forEach((name, value) -> {
            if (value.equals(settings.get(name))) {
                given.put(name, value);
                written.remove(name);
                tokened.put(name, RequestSent.given(name));
            }
        });
        return builder().method(route.getMethod()).address(Urls.shown(plain(route.getUrl().getFile()))).values(written)
                .given(new ArrayList<>(given.keySet())).request(RequestSent.of(Requests.of(route, tokened))
                        .typedAs(Requests.of(route, values).getBody(), given)).build();
    }

    Behaviour answered(final Page page, final List<String> sent) {
        return toBuilder().status(page.getStatus()).endedAt(plain(page.getUrl().getFile())).statements(sent)
                .reason(page.getStatus() / 100 == 4 ? Rejections.firstNamed(page.getBody()) : "").build();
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
}
