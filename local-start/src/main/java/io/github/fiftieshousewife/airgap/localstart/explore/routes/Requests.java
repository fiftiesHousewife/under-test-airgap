package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The request a route's try sends: an operation's, as its API document describes it, with its values in its path,
// query, headers and body; else a page's form, as a browser sends it, posted, or as a GET's query
public final class Requests {

    private Requests() {
    }

    // The route for an operation an API document describes, with its fields; one it needn't send, optional, unless
    // the person gives it a value, which is then sent every time
    public static Route of(final Operation operation, final Set<String> valued) {
        final Route route = Route.mapped(operation.getMethod(), operation.getUrl()).serving(operation);
        operation.fields().forEach((name, given) -> {
            if (operation.isOptional(name) && !valued.contains(name)) {
                route.addOptional(name);
            } else {
                route.addField(name, given);
            }
        });
        return route;
    }

    public static Sent of(final Route route, final Map<String, String> values) throws IOException {
        if (route.getOperation() != null) {
            return route.getOperation().sent(values);
        }
        final String form = encoded(values);
        final Sent.SentBuilder sent = Sent.builder().method(route.getMethod())
                .headers(Collections.<String, String>emptyMap()).body("").contentType("");
        if ("POST".equals(route.getMethod())) {
            return sent.url(route.getUrl()).body(form).contentType("application/x-www-form-urlencoded").build();
        }
        return sent.method("GET").url(form.isEmpty() ? route.getUrl() : Urls.of(route.getUrl() + "?" + form)).build();
    }

    // A GET of the address, as a redirect is followed
    public static Sent get(final URL url) {
        return Sent.builder().method("GET").url(url).headers(Collections.<String, String>emptyMap()).body("")
                .contentType("").build();
    }

    private static String encoded(final Map<String, String> values) throws UnsupportedEncodingException {
        final List<String> pairs = new ArrayList<>();
        for (final Map.Entry<String, String> value : values.entrySet()) {
            pairs.add(URLEncoder.encode(value.getKey(), "UTF-8") + "=" + URLEncoder.encode(value.getValue(), "UTF-8"));
        }
        return String.join("&", pairs);
    }
}
