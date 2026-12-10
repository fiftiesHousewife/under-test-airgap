package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Each route answered with a server error, with why (see ServerError), and the first stack trace the application
// logged while the request ran (see LoggedTrace): the lines its log, start.log beside the explorer's, gained
// since the last request. Lines logged before exploring began are skipped
final class ServerErrors {

    static final String APPLICATION_LOG = "start.log";

    private final GrowingFile applicationLog;
    private final Map<String, String> byRoute = new LinkedHashMap<>();

    ServerErrors(final File folder) throws IOException {
        this.applicationLog = new GrowingFile(new File(folder, APPLICATION_LOG));
        applicationLog.gained();
    }

    // Called after each request, so the log's lines are read request by request; why: null if no server error
    void after(final String route, final String why) throws IOException {
        final String logged = applicationLog.gained();
        if (why != null) {
            byRoute.putIfAbsent(route, LoggedTrace.firstIn(logged)
                    .map(cause -> why + "; the application logged " + cause).orElse(why));
        }
    }

    List<String> shown() {
        return byRoute.entrySet().stream().map(error -> Urls.shown(error.getKey()) + ": " + error.getValue())
                .collect(Collectors.toList());
    }
}
