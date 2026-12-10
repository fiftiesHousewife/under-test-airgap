package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

// The fields an API document marks optional that the application's 400 named as missing, by operation. Each is a fault
// in the document or in the application, which the log's summary lists and the console shows (see the decision record
// on a field an API document marks optional that the application requires)
final class DocumentMismatches {

    private DocumentMismatches() {
    }

    static Map<String, List<String>> in(final Collection<Route> routes) {
        final Map<String, List<String>> found = new TreeMap<>();
        routes.stream().filter(route -> route.getOperation() != null && route.getOperation().isDescribed())
                .forEach(route -> {
                    final List<String> fields = notMarkedRequired(route.getOperation(), route.getRequired());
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
        found.forEach((key, fields) -> progress.row("[!] " + key + ": the API document marks " + String.join(", ",
                fields) + " optional, and the application's 400 said " + (fields.size() == 1 ? "it is" : "they are")
                + " missing"));
    }

    private static List<String> notMarkedRequired(final Operation operation, final Collection<String> required) {
        return required.stream().filter(operation::isOptional).collect(Collectors.toList());
    }
}
