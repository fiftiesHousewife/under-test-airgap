package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.OptionalCheck;
import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.Rejection;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

// The fields an API document marks optional that the application needs, a 400 having named them as missing or a binary
// chop found them, by operation, unless a 2xx without them showed otherwise (see OptionalCheck). Each is a fault
// in the document or in the application, which the log's summary lists and the console shows (see the decision record
// on a field an API document marks optional that the application requires). And the fields it lists that the
// application rejects, alone or beside another, which a coverage chop confirmed (see Rejection)
final class DocumentMismatches {

    private DocumentMismatches() {
    }

    static Map<String, List<String>> in(final Collection<Route> routes) {
        final Map<String, List<String>> found = new TreeMap<>();
        routes.stream().filter(route -> route.getOperation() != null && route.getOperation().isDescribed())
                .forEach(route -> {
                    final List<String> fields = OptionalCheck.named(route.getOperation(), route.getRequired())
                            .stream().filter(route.getCheck()::isNeeded).collect(Collectors.toList());
                    if (!fields.isEmpty()) {
                        found.put(Urls.shown(route.key()), fields);
                    }
                });
        return found;
    }

    // Puts the mismatches in the summary, and shows each on the console
    static void addTo(final Map<String, Object> summary, final Collection<Route> routes, final Progress progress) {
        final Map<String, List<String>> found = in(routes);
        summary.put("document_mismatches", found);
        found.forEach((key, fields) -> progress.row(String.format(Locale.ROOT, "[!] %s: the API document marks %s"
                + " optional, and the application rejects a request without %s", key, String.join(", ", fields),
                fields.size() == 1 ? "it" : "them")));
        summary.put("document_rejections", rejectedIn(routes));
        routes.forEach(route -> route.getCheck().getRejections()
                .forEach(rejection -> progress.row(shown(route, rejection))));
    }

    private static String shown(final Route route, final Rejection rejection) {
        final String beside = String.join(", ", rejection.getBeside().keySet());
        return String.format(Locale.ROOT, "[!] %s: the API document lists %s, and the application rejects %s",
                Urls.shown(route.key()), String.join(", ", rejection.getFields().keySet()),
                beside.isEmpty() ? "it" : "it beside " + beside);
    }

    // Each route's rejections, as the summary holds them: the fields with the values sent, those beside, the message
    static Map<String, List<Map<String, Object>>> rejectedIn(final Collection<Route> routes) {
        final Map<String, List<Map<String, Object>>> found = new TreeMap<>();
        routes.stream().filter(route -> !route.getCheck().getRejections().isEmpty())
                .forEach(route -> found.put(Urls.shown(route.key()), route.getCheck().getRejections().stream()
                        .map(DocumentMismatches::written).collect(Collectors.toList())));
        return found;
    }

    private static Map<String, Object> written(final Rejection rejection) {
        final Map<String, Object> each = new LinkedHashMap<>();
        each.put("fields", rejection.getFields());
        each.put("beside", rejection.getBeside());
        each.put("message", rejection.getMessage());
        return each;
    }
}
