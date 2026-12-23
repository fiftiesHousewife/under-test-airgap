package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.login.LoginAgain;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.DriveStamp;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.Builder;

// One create run by GraphCreate, through GraphRun, so the rows it needs are made first through the API, each request
// sent with the login's headers. The login is done before the run's evidence starts reading the SQL record, so its
// queries aren't the first request's
@Builder
final class GraphCreateRun {

    private final ExploreSettings settings;
    private final File loop;
    private final KeptApplication app;
    private final String document;
    private final String create;
    private final Map<String, Object> given;

    void run() throws IOException {
        final String asked = CreateDocument.of(document, settings.getBase(), create).operation().key();
        final ServerFaults faults = new ServerFaults(app.folder(), "graph-" + DriveStamp.of(Clock.systemUTC()));
        final Map<String, String> login = login(faults);
        GraphRun.builder()
                .app(app)
                .settings(settings)
                .faults(faults)
                .wire((ignoredCreate, ignoredBody, request) -> ReplaySending.send(request, login,
                        request.getHeaders().get(ServerFaults.ID_HEADER)))
                .given(Collections.singletonMap(asked, given))
                .build()
                .run(Collections.singletonList(asked));
    }

    // The settings' headers and the recorded login's token, the login done again, as the application may have started
    // again since the token was given; the token recorded where the login gets none
    private Map<String, String> login(final ServerFaults faults) throws IOException {
        final Map<String, String> login = new LinkedHashMap<>(settings.getHeaders());
        final Map<String, String> again = LoginAgain.headers(loop, settings.getBase(), sent -> loginSent(sent, faults));
        login.putAll(again.isEmpty() ? RecordedLogin.headersIn(loop) : again);
        return login;
    }

    private Optional<String> loginSent(final Sent sent, final ServerFaults faults) throws IOException {
        if (!settings.allows(sent.getUrl())) {
            return Optional.empty();
        }
        final ReplaySending.Response response = ReplaySending.send(sent, settings.getHeaders(), faults.nextId());
        return response.getStatus() / 100 == 2 ? Optional.of(response.getBody()) : Optional.empty();
    }
}
