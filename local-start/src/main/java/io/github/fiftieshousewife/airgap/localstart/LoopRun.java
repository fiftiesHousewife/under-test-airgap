package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLaunch;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLibraries;
import io.github.fiftieshousewife.airgap.localstart.servers.AnswerRound;
import io.github.fiftieshousewife.airgap.localstart.servers.Exchanges;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratedAnswers;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratorCommand;
import io.github.fiftieshousewife.airgap.localstart.servers.ParsedRequest;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * One run of the loop, as the Gradle plugin and the Maven plugin both make it: the stand-in servers and database
 * servers started for its length, each start the build tool's start command, its profile, generator's files and start
 * log in its folder. The libraries are how the build tool fetches what a database server runs on.
 */
@Builder
public final class LoopRun {

    private final LocalStartSettings settings;
    private final File root;
    private final List<String> command;
    private final File directory;
    private final Map<String, String> environment;
    private final File report;
    private final File folder;
    @Builder.Default
    private final ServerLibraries libraries = ServerLibraries.none();

    /**
     * @return how the loop ended
     * @throws IOException if a stand-in or database server can't start, or the loop's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    public Outcome run() throws IOException, InterruptedException {
        final List<String> start = DialectStandIns.writeRedirects(settings, report)
                ? DialectStandIns.withH2(command, libraries) : command;
        try (StandInServers servers = StandInServers.start(settings, root,
                Exchanges.into(new File(folder, Exchanges.FILE), Clock.systemUTC()));
                DatabaseServers databases = DatabaseServers.start(settings, ServerLaunch.builder()
                        .java(command.get(0)).libraries(libraries).folder(folder).build())) {
            return LocalStart.builder().standIns(new StandIns(settings, servers, databases))
                    .maxStarts(settings.getMaxStarts())
                    .report(report).profile(new File(folder, "application-local.properties"))
                    .answers(AnswerRound.builder().servers(servers).parsed(ParsedRequest.fileFor(report))
                            .answers(new GeneratedAnswers(GeneratorCommand.of(start, folder), folder))
                            .folder(folder).build())
                    .localPorts(localPorts(servers, databases)).starter(starter(start)).build().run();
        }
    }

    private LocalPorts localPorts(final StandInServers servers, final DatabaseServers databases) {
        final Set<Integer> opened = new HashSet<>(servers.ports());
        opened.addAll(databases.ports());
        return new LocalPorts(opened, settings.getLocalPorts());
    }

    private ProcessStarter starter(final List<String> start) {
        return ProcessStarter.builder().command(start).directory(directory).environment(environment)
                .readyLog(settings.getReadyLog()).timeLimitSeconds(settings.getTimeLimitSeconds())
                .settleSeconds(settings.getSettleSeconds()).log(new File(folder, "start.log")).build();
    }
}
