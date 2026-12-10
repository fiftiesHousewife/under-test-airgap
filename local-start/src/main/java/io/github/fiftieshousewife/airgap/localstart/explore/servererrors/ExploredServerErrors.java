package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Each route answered with a server error, with why (see ServerError), and the first stack trace the application
 * logged while the request ran (see LoggedTrace): the lines its log, start.log beside the explorer's, gained
 * since the last request. Lines logged before exploring began are skipped.
 */
public final class ExploredServerErrors {

    static final String APPLICATION_LOG = "start.log";

    private final GrowingFile applicationLog;
    private final Map<String, String> byRoute = new LinkedHashMap<>();

    /**
     * @param folder where the explorer's log and the application's are
     * @throws IOException if the application's log can't be read
     */
    public ExploredServerErrors(final File folder) throws IOException {
        this.applicationLog = new GrowingFile(new File(folder, APPLICATION_LOG));
        applicationLog.gained();
    }

    /**
     * Called after each request, so the log's lines are read request by request.
     *
     * @param route the route sent, by its key
     * @param why why the response is a server error (see ServerError); null if it isn't one
     * @throws IOException if the application's log can't be read
     */
    public void after(final String route, final String why) throws IOException {
        final String logged = applicationLog.gained();
        if (why != null) {
            byRoute.putIfAbsent(route, LoggedTrace.firstIn(logged)
                    .map(cause -> why + "; the application logged " + cause).orElse(why));
        }
    }

    /** @return each route with a server error, shown with why and what the application logged */
    public List<String> shown() {
        return byRoute.entrySet().stream().map(error -> Urls.shown(error.getKey()) + ": " + error.getValue())
                .collect(Collectors.toList());
    }
}
