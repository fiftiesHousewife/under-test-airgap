package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.Explorer;
import io.github.fiftieshousewife.airgap.localstart.explore.StartSnapshot;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.localstart.servers.SigningKeys;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.Exercise;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import io.github.fiftieshousewife.airgap.localstart.starting.InTurn;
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
    private final List<String> start = Collections.emptyList();

    // Both in turn; null if neither is set. In a start only, to keep each table as the application starts, neither:
    // just the data's snapshot
    Exerciser inTurn() throws IOException {
        return startOnly ? new StartSnapshot(SchemaRound.recordOf(report))
                : InTurn.of(Arrays.asList(exercise(), explorer()));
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
                .approved(Explorer.approvedIn(root)).pages(pages).project(root).headers(loggedIn()).start(start)
                .documents(files.stream().filter(file -> ApiDocument.wants(file.getName()))
                        .collect(Collectors.toList()))
                .build();
    }

    // The explorer's login where a login server's signing keys are stood in for: a token signed with the loop's key,
    // holding the explore settings' token_claims after a subject of its own
    private Map<String, String> loggedIn() throws IOException {
        if (settings.getSystems().stream().noneMatch(system -> SigningKeys.APPROACH.equals(system.getApproach()))) {
            return Collections.emptyMap();
        }
        final Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", "airgap");
        settings.getExplore().getTokenClaims().forEach((name, value) -> claims.put(String.valueOf(name), value));
        return Collections.singletonMap("Authorization", "Bearer " + SigningKeys.in(folder).token(claims,
                Clock.systemUTC()));
    }
}
