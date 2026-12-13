package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.accepting.BuiltFiles;
import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import io.github.fiftieshousewife.airgap.localstart.choosing.Choosing;
import io.github.fiftieshousewife.airgap.localstart.classpath.ApplicationName;
import io.github.fiftieshousewife.airgap.localstart.classpath.ClassPathResources;
import io.github.fiftieshousewife.airgap.localstart.classpath.Places;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.console.CarriedOnNumbers;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLaunch;
import io.github.fiftieshousewife.airgap.localstart.databases.ServerLibraries;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.h2check.H2Checks;
import io.github.fiftieshousewife.airgap.localstart.procedures.StubDrafts;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaRound;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTables;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.Profiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.SchemaMaker;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.SchemaSources;
import io.github.fiftieshousewife.airgap.localstart.servers.AnswerRound;
import io.github.fiftieshousewife.airgap.localstart.servers.Exchanges;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratedAnswers;
import io.github.fiftieshousewife.airgap.localstart.servers.GeneratorCommand;
import io.github.fiftieshousewife.airgap.localstart.servers.ParsedRequest;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.AgentNever;
import io.github.fiftieshousewife.airgap.localstart.starting.AgentPasswords;
import io.github.fiftieshousewife.airgap.localstart.starting.ProcessStarter;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import io.github.fiftieshousewife.airgap.localstart.starting.SettingsFiles;
import java.io.File;
import java.io.IOException;
import java.time.Clock;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

/** One run of local start, as both plugins make it. The libraries fetch what a database server runs on. */
@Builder(toBuilder = true)
public final class LoopRun implements Attempts.Attempt {

    private final LocalStartSettings settings;
    private final File root;
    private final List<String> command;
    private final File directory;
    private final Map<String, String> environment;
    private final File report;
    private final File folder;
    @Builder.Default
    private final ServerLibraries libraries = ServerLibraries.none();
    @Builder.Default
    private final Progress progress = Progress.NONE;
    private final boolean startOnly;

    /**
     * @return how the loop ended, after any attempts again with stand-ins it chose itself
     * @throws IOException if a stand-in or database server can't start, or the loop's files can't be read or written
     * @throws InterruptedException if the build is stopped
     */
    public Outcome run() throws IOException, InterruptedException {
        Fixtures.of(root, directory).movedFromTesting().forEach(progress::row);
        final Outcome ended = Attempts.untilNothingMoreChosen(toBuilder().progress(new CarriedOnNumbers(progress))
                .build());
        progress.ended(ended.isFinished() ? "finished" : "stopped", Afterwards.builder().settings(settings).root(root)
                .folder(folder).relaunch(this::attempt).startOnly(arguments -> toBuilder().startOnly(true)
                        .command(Stream.concat(command.stream(), arguments.stream()).collect(Collectors.toList()))
                        .build().attempt())
                .command(command).project(directory).environment(environment).build().rows(ended));
        return ended;
    }

    @Override
    public LoopRun withChosenFor(final List<CallToUnknownSystem> calls) throws IOException {
        final List<ExternalSystem> chosen = Choosing.builder().settings(settings).root(root).folder(folder)
                .progress(progress).build().choose(calls);
        return chosen.isEmpty() ? null : toBuilder().settings(settings.withChosen(chosen)).build();
    }

    @Override
    public Outcome attempt() throws IOException, InterruptedException {
        Attempts.before(folder, report, progress);
        final List<File> places = Places.of(command, root);
        final List<Resource> files = ClassPathResources.of(places, Attempts::isRead);
        final Profiles profiles = Profiles.of(command, environment, files);
        LocalProfile.checkActive(settings.getSystems(), profiles, files);
        final List<SchemaMaker> makers = SchemaSources.of(files, profiles);
        final LocalStartSettings used = makers.isEmpty() ? settings : settings.withNoSchemaForChosenSystems();
        final SchemaFiles schemas = new SchemaFiles(root, directory, folder);
        final List<String> start = AgentNever.in(used, AgentPasswords.in(settings.isAnyPassword(), DialectStandIns
                .writeRedirects(used, report, schemas) ? DialectStandIns.withH2(command, libraries) : command));
        BuiltFiles.clearIn(folder, SchemaRound.recordOf(report));
        final List<MappedTable> mapped = MappedTables.of(files, places);
        final String verdict = shown(Collections.singletonList(SchemaSources.verdict(makers, mapped,
                ApplicationName.of(Places.mainClass(command))))).get(0);
        final H2Checks checks = h2Checks(start);
        final Outcome outcome = loop(start, checks.schemaRound(used.getSystems(), mapped), starter(start, files));
        return outcome.withFirstStarts(verdict, shown(checks.ownSchemas(used.getSystems())),
                shown(StubDrafts.write(used, folder, SchemaRound.recordOf(report))));
    }

    // Lines the console shows as the loop goes, as well as the build tool when it ends
    private List<String> shown(final List<String> lines) {
        lines.forEach(progress::row);
        return lines;
    }

    private Outcome loop(final List<String> start, final Round schemaRound, final ProcessStarter starter)
            throws IOException, InterruptedException {
        try (StandInServers servers = StandInServers.start(settings, Fixtures.of(root, directory),
                Exchanges.into(new File(folder, Exchanges.FILE), Clock.systemUTC()));
                DatabaseServers databases = DatabaseServers.start(settings, ServerLaunch.builder()
                        .java(command.get(0)).libraries(libraries).folder(folder)
                        .schemas(new SchemaFiles(root, directory, folder)).build())) {
            return LocalStart.builder().standIns(new StandIns(settings, servers, databases)).report(report)
                    .maxStarts(settings.getMaxStarts()).profile(new File(folder, "application-local.properties"))
                    .rounds(Arrays.asList(schemaRound, AnswerRound.builder().servers(servers)
                            .parsed(ParsedRequest.fileFor(report)).folder(folder)
                            .answers(new GeneratedAnswers(GeneratorCommand.of(start, folder), folder)).build()))
                    .localPorts(LocalPorts.of(servers, databases, settings.getLocalPorts())).progress(progress)
                    .starter(starter.toBuilder().before(SettingsFiles.putBackBefore(SchemaRound.markingEachLaunch(
                            databases::fresh, report), directory)).build()).build().run();
        }
    }

    private H2Checks h2Checks(final List<String> start) {
        return H2Checks.builder().start(start).libraries(libraries).root(root).project(directory).folder(folder)
                .report(report).timeLimitSeconds(settings.getTimeLimitSeconds())
                .application(ApplicationName.of(Places.mainClass(start))).build();
    }

    private ProcessStarter starter(final List<String> start, final List<Resource> files) throws IOException {
        return ProcessStarter.builder().command(start).directory(directory).environment(environment)
                .readyLog(settings.getReadyLog()).timeLimitSeconds(settings.getTimeLimitSeconds())
                .settleSeconds(settings.getSettleSeconds()).log(new File(folder, "start.log"))
                .exercise(Exercisers.builder().settings(settings).root(root).folder(folder).report(report).files(files)
                        .progress(progress).startOnly(startOnly).start(start).build().inTurn()).build();
    }
}
