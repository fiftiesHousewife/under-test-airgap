package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.servers.AnswerRound;
import io.github.fiftieshousewife.airgap.localstart.servers.Exchanges;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratedAnswers;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratorCommand;
import io.github.fiftieshousewife.airgap.localstart.servers.ParsedRequest;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * One run of the loop, as the Gradle plugin and the Maven plugin both make it: the stand-in servers started for its
 * length, each start the build tool's start command, its profile, generator's files and start log in its folder.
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

    /**
     * @return how the loop ended
     * @throws IOException if a stand-in server can't start, or the loop's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    public Outcome run() throws IOException, InterruptedException {
        try (StandInServers servers = StandInServers.start(settings, root,
                Exchanges.into(new File(folder, Exchanges.FILE), Clock.systemUTC()))) {
            return LocalStart.builder().standIns(new StandIns(settings, servers)).maxStarts(settings.getMaxStarts())
                    .report(report).profile(new File(folder, "application-local.properties"))
                    .answers(AnswerRound.builder().servers(servers).parsed(ParsedRequest.fileFor(report))
                            .answers(new GeneratedAnswers(GeneratorCommand.of(command, folder), folder))
                            .folder(folder).build())
                    .starter(starter()).build().run();
        }
    }

    private ProcessStarter starter() {
        return ProcessStarter.builder().command(command).directory(directory).environment(environment)
                .readyLog(settings.getReadyLog()).timeLimitSeconds(settings.getTimeLimitSeconds())
                .settleSeconds(settings.getSettleSeconds()).log(new File(folder, "start.log")).build();
    }
}
