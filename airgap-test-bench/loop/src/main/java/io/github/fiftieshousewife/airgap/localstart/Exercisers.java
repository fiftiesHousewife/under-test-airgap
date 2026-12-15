package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.explore.StartSnapshot;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.localstart.servers.Login;
import io.github.fiftieshousewife.airgap.localstart.servers.SigningKeys;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.Exercise;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import io.github.fiftieshousewife.airgap.localstart.starting.InTurn;
import io.github.fiftieshousewife.airgap.localstart.starting.KeptDocument;
import io.github.fiftieshousewife.airgap.localstart.starting.KeptRunning;
import io.github.fiftieshousewife.airgap.localstart.starting.ProcessStarter;
import io.github.fiftieshousewife.airgap.localstart.starting.WhenReady;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.web.ServedPages;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Builder;

// What the loop runs once a start is ready: the project's own exercise, if it has one, then the explorer, with the
// application's own pages, if the settings say how to explore. The exercise goes first, so what it makes (a user, an
// order) is there for the explorer's pages to show; each writes its own log.
@Builder
final class Exercisers {

    private final LocalStartSettings settings;
    private final File root;
    private final File folder;
    private final File report;
    private final List<Resource> files;
    @Builder.Default
    private final Progress progress = Progress.NONE;
    private final boolean startOnly;
    @Builder.Default
    private final WhenReady whenReady = WhenReady.EXERCISED;
    @Builder.Default
    private final List<String> start = Collections.emptyList();

    // The application's start, running these once it is ready
    ProcessStarter starter(final File directory, final Map<String, String> environment) throws IOException {
        return ProcessStarter.builder().command(start).directory(directory).environment(environment)
                .readyLog(settings.getReadyLog()).timeLimitSeconds(settings.getTimeLimitSeconds())
                .settleSeconds(settings.getSettleSeconds()).log(new File(folder, "start.log")).exercise(inTurn())
                .build();
    }

    // Both in turn; null if neither is set. In a start only, to keep each table as the application starts, neither:
    // just the data's snapshot. In a start kept running, neither: the application waits for a person's requests,
    // after the explorer has run only the creates if they are to be measured (see WhenReady)
    Exerciser inTurn() throws IOException {
        if (whenReady.isKeptRunning()) {
            final Exerciser kept = InTurn.of(Arrays.asList(document(), new KeptRunning(folder, running())));
            return whenReady.isCreatesOnly() ? InTurn.of(Arrays.asList(explorer(), kept)) : kept;
        }
        return startOnly ? new StartSnapshot(SchemaRound.recordOf(report))
                : InTurn.of(Arrays.asList(exercise(), explorer()));
    }

    // Where the application serves, how to log in, and where its SQL record and report are
    private Map<String, Object> running() throws IOException {
        final Map<String, Object> running = new LinkedHashMap<>();
        running.put("base", settings.getExplore() == null ? null : settings.getExplore().getBase().toString());
        final Login login = settings.getExplore() == null ? Login.NONE : loggedIn();
        running.put("headers", login.getHeaders());
        running.put("user", login.getUser());
        running.put("record", SchemaRound.recordOf(report).getAbsolutePath());
        running.put("report", report.getAbsolutePath());
        running.put("api_document", settings.getExplore() == null ? null
                : new File(folder, KeptDocument.FILE).getAbsolutePath());
        running.put("start", start);
        running.put("settings", new File(root, LocalStartSettings.FILE).getAbsolutePath());
        return running;
    }

    // The application's API document kept for a tool sending it requests, where the settings say how to explore
    private Exerciser document() {
        return settings.getExplore() == null ? null : KeptDocument.builder().settings(settings.getExplore())
                .project(root).folder(folder).documents(files.stream().filter(file -> ApiDocument.wants(file.getName()))
                        .collect(Collectors.toList())).build();
    }

    private Exerciser exercise() {
        return settings.getExercise().isEmpty() ? null : Exercise.builder().command(settings.getExercise())
                .directory(root).timeLimitSeconds(settings.getTimeLimitSeconds())
                .log(new File(folder, "exercise.log")).build();
    }

    private Exerciser explorer() throws IOException {
        if (settings.getExplore() == null) {
            return null;
        }
        final List<Resource> pages = new ArrayList<>();
        files.stream().filter(file -> ServedPages.reads(file.getName())).forEach(pages::add);
        return Explorer.builder().settings(settings.getExplore()).progress(progress)
                .record(SchemaRound.recordOf(report)).routes(RegisteredRoute.fileFor(report))
                .log(new File(folder, Explorer.LOG))
                .approved(Explorer.approvedIn(root)).pages(pages).project(root).login(loggedIn()).start(start)
                .createsOnly(whenReady.isCreatesOnly())
                .documents(files.stream().filter(file -> ApiDocument.wants(file.getName()))
                        .collect(Collectors.toList()))
                .build();
    }

    // The explorer's login where a login server's signing keys are stood in for: a token signed with the loop's key,
    // holding the explore settings' token_claims after a subject of its own
    private Login loggedIn() throws IOException {
        if (settings.getSystems().stream().noneMatch(system -> SigningKeys.APPROACH.equals(system.getApproach()))) {
            return Login.NONE;
        }
        final Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", Login.SUBJECT);
        settings.getExplore().getTokenClaims().forEach((name, value) -> claims.put(String.valueOf(name), value));
        return new Login(Collections.singletonMap("Authorization", "Bearer " + SigningKeys.in(folder).token(claims,
                Clock.systemUTC())), Login.SUBJECT);
    }
}
