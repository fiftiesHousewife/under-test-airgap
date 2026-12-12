package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.RegisteredOperations;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.web.FormText;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The request a route's try sends: an operation's, as its API document describes it, with its values in its path,
// query, headers and body; else a page's form, as a browser sends it, posted, or as the query of the route's method
public final class Requests {

    private static final Pattern PARAMETER = Pattern.compile("(?i)%7B[^/]*%7D|\\{[^/]*}");
    private static final Set<String> SENDING_A_BODY = new HashSet<>(Arrays.asList("POST", "PUT", "PATCH"));

    private Requests() {
    }

    // The route for an operation an API document describes, with its fields and the document's example for each; one
    // it needn't send, optional, unless the person gives it a value, which is then sent every time
    // The route for one the application registered: an operation if its path holds a variable the explorer fills, or
    // its handler reads a JSON object and its method sends a body; else its fields as the form or query of its method
    static Route of(final RegisteredRoute registered, final Set<String> valued) {
        if (registered.isJsonBody() && SENDING_A_BODY.contains(registered.getMethod())
                || !Urls.unfilled(registered.getUrl().getPath()).isEmpty()) {
            return of(RegisteredOperations.withAJsonBody(registered), valued);
        }
        final Route route = Route.mapped(registered.getMethod(), registered.getUrl());
        registered.getFields().forEach(route::addField);
        return route;
    }

    // The same route found twice, merged; but an API document's is kept whole over one only its handler's fields
    // describe, as it holds their types
    static Route preferred(final Route kept, final Route other) {
        final boolean keptDescribed = isDescribed(kept);
        return keptDescribed == isDescribed(other) ? kept.merge(other) : (keptDescribed ? kept : other);
    }

    // Whether an API document's route takes the place of another of its method, not a link, that only a handler's
    // fields describe and whose path its template matches, as /orders/{id} does /orders/1
    static boolean replaces(final Route described, final Route other) {
        final boolean handlers = !isDescribed(other) && !other.isLinked();
        return handlers && isDescribed(described) && isOnTemplateOf(described, other);
    }

    private static boolean isOnTemplateOf(final Route described, final Route other) {
        return described.getMethod().equals(other.getMethod())
                && templateOf(described).matcher(other.getUrl().getPath()).matches();
    }

    private static Pattern templateOf(final Route route) {
        return Pattern.compile(Arrays.stream(route.getUrl().getPath().split("/", -1)).map(part -> PARAMETER.matcher(
                part).matches() ? "[^/]+" : Pattern.quote(part)).collect(Collectors.joining("/")));
    }

    private static boolean isDescribed(final Route route) {
        return route.getOperation() != null && route.getOperation().isDescribed();
    }

    // The login the settings hold, where no page holds its form: a form of its fields posted to its path
    public static Optional<Route> login(final ExploreSettings settings) throws MalformedURLException {
        if (settings.getLoginPath().isEmpty()) {
            return Optional.empty();
        }
        final Route login = new Route("POST", Urls.resolve(settings.getBase(), settings.getLoginPath()));
        settings.getLoginFields().forEach(name -> login.addField(name, ""));
        return Optional.of(login);
    }

    public static Route of(final Operation operation, final Set<String> valued) {
        final Route route = Route.mapped(operation.getMethod(), operation.getUrl());
        route.setOperation(operation);
        operation.fields().forEach((name, given) -> {
            route.addField(name, given);
            if (operation.isOptional(name) && !valued.contains(name)) {
                route.sendAlone(name);
            }
        });
        return route;
    }

    public static Sent of(final Route route, final Map<String, String> values) throws IOException {
        if (route.getOperation() != null) {
            return route.getOperation().sent(values);
        }
        final String form = FormText.of(values);
        final Sent.SentBuilder sent = Sent.builder().method(route.getMethod())
                .headers(Collections.<String, String>emptyMap()).body("").contentType("");
        if ("POST".equals(route.getMethod())) {
            return sent.url(route.getUrl()).body(form).contentType("application/x-www-form-urlencoded").build();
        }
        return sent.url(form.isEmpty() ? route.getUrl() : Urls.of(route.getUrl() + "?" + form)).build();
    }

    // A GET of the address, as a redirect is followed
    public static Sent get(final URL url) {
        return Sent.builder().method("GET").url(url).headers(Collections.<String, String>emptyMap()).body("")
                .contentType("").build();
    }

    static boolean isOnPathOf(final Route route, final Route other) {
        return route.getUrl().getPath().equals(other.getUrl().getPath());
    }
}
