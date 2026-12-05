package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.classpath.OwnCode;
import io.github.fiftieshousewife.airgap.localstart.starting.Processes;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import lombok.Getter;

// One running PostgresServer, in its own JVM, in postgres-<system>/ in the loop's folder: started with the databases
// to make, on the plugin's own code first and the fetched jars, each checked against the checksums the plugin was
// built with; ready once it has written its port, user and password; stopped by closing its input. Data a killed run
// left is removed first. Before each start its database is made fresh, the schema given made. Its output is kept in
// postgres-<system>.log. The first start on a machine unpacks Postgres, so it is given minutes.
@SuppressFBWarnings(value = {"COMMAND_INJECTION", "PATH_TRAVERSAL_IN"},
        justification = "The build's own java and the loop's own jars and files")
final class PostgresProcess implements Closeable {

    static final String SERVER = "io.github.fiftieshousewife.airgap.localstart.databases.PostgresServer";
    private static final long TIME_LIMIT_MILLIS = TimeUnit.MINUTES.toMillis(5);
    private static final long POLL_MILLIS = 200;
    private static final int STOP_SECONDS = 30;
    private static final int LOG_LINES = 15;

    private final Process process;
    @Getter
    private final int port;
    @Getter
    private final String user;
    @Getter
    private final String password;

    private final FreshRequests requests;

    private PostgresProcess(final Process process, final Properties server, final File folder) {
        this.process = process;
        this.requests = new FreshRequests(process, new File(folder, PostgresServer.FRESH_FILE), TIME_LIMIT_MILLIS);
        this.port = Integer.parseInt(server.getProperty("port", "0").trim());
        this.user = server.getProperty("user");
        this.password = server.getProperty("password");
    }

    // system: the system's id, which names its folder and log; databases: to make, besides postgres
    static PostgresProcess start(final ServerLaunch launch, final String system, final List<String> databases)
            throws IOException, InterruptedException {
        SharedMemory.requireFree();
        final File folder = new File(launch.getFolder(), "postgres-" + system);
        removed(new File(folder, "data").toPath());
        Files.deleteIfExists(new File(folder, PostgresServer.SERVER_FILE).toPath());
        Files.createDirectories(folder.toPath());
        final List<String> command = new ArrayList<>();
        command.add(launch.getJava());
        command.add("-cp");
        command.add(classPath(launch.getLibraries()));
        command.add(SERVER);
        command.add(folder.getAbsolutePath());
        command.addAll(databases);
        final File log = new File(launch.getFolder(), "postgres-" + system + ".log");
        final Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log).start();
        return new PostgresProcess(process, onceReady(process, new File(folder, PostgresServer.SERVER_FILE), log),
                folder);
    }

    // The plugin's own code first, so no fetched jar can stand in for the server, then the fetched jars, checked
    private static String classPath(final ServerLibraries libraries) throws IOException {
        final List<File> fetched = libraries.fetch(PostgresLibraries.coordinates(System.getProperty("os.name"),
                System.getProperty("os.arch")), PostgresLibraries.BINARIES_GROUP);
        PostgresLibraries.check(fetched);
        final List<String> path = new ArrayList<>();
        path.add(OwnCode.classPath());
        fetched.forEach(jar -> path.add(jar.getAbsolutePath()));
        return String.join(File.pathSeparator, path);
    }

    private static Properties onceReady(final Process process, final File serverFile, final File log)
            throws IOException, InterruptedException {
        final long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIME_LIMIT_MILLIS);
        while (!serverFile.isFile()) {
            if (!process.isAlive() || System.nanoTime() > until) {
                process.destroyForcibly().waitFor();
                throw new IOException("the Postgres server didn't start: the end of " + log + ":\n" + endOf(log));
            }
            Thread.sleep(POLL_MILLIS);
        }
        final Properties server = new Properties();
        try (InputStream in = Files.newInputStream(serverFile.toPath())) {
            server.load(in);
        }
        return server;
    }

    // The log's last lines, where a server that didn't start says why
    private static String endOf(final File log) throws IOException {
        final List<String> lines = Files.readAllLines(log.toPath(), StandardCharsets.UTF_8);
        return String.join("\n", lines.subList(Math.max(0, lines.size() - LOG_LINES), lines.size()));
    }

    private static void removed(final Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> all = Files.walk(folder)) {
            for (final Path each : (Iterable<Path>) all.sorted(Comparator.reverseOrder())::iterator) {
                Files.delete(each);
            }
        }
    }

    // Has the database made fresh, its user's objects dropped and the schema, if any, made
    void fresh(final String database, final File schema) throws IOException, InterruptedException {
        requests.ask(database, schema);
    }

    @Override
    public void close() throws IOException {
        process.getOutputStream().close();
        try {
            Processes.finished(process, STOP_SECONDS);
        } catch (InterruptedException stopped) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }
}
