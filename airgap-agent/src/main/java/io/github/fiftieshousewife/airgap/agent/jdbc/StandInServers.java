package io.github.fiftieshousewife.airgap.agent.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.agent.LocalStartFiles;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.CodeSource;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

/**
 * In a local start, an H2 TCP server for each database standing in, so the local-start loop's explorer can read the
 * stand-in's rows, and make rows, from outside the application's JVM. Each server serves one database under a key
 * made for the run, which is the only database name the server accepts, and accepts connections only from this
 * machine. Its threads are daemons, so the server ends with the application. A line of
 * {@code <report>-h2-servers.jsonl} holds each database's H2 URL, as the application's connections open it, the URL
 * that reaches the database through its server, and the jar H2 was loaded from.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The file beside the agent's own report")
public final class StandInServers {

    private static final String H2 = "jdbc:h2:";
    private static final SecureRandom KEYS = new SecureRandom();
    private static final Set<String> DATABASES_SERVED = new HashSet<>();
    private static volatile Path file;

    private StandInServers() {
    }

    /**
     * @param report the report's path: the servers' file is written beside it
     * @param run the kind of JVM: servers start only in {@code local-start}, where every database is a stand-in
     */
    public static void open(final Path report, final String run) {
        final File beside = LocalStartFiles.beside(report, run, "h2-servers");
        file = beside == null ? null : beside.toPath();
    }

    // The connection to a stand-in database, once a server serves that database: the first connection to it starts the
    // server, with H2 from the class loader that opened the database
    static Object served(final Object connection, final ClassLoader loader, final String url)
            throws ReflectiveOperationException, IOException {
        final Path into = file;
        if (into == null || !url.startsWith(H2)) {
            return connection;
        }
        synchronized (DATABASES_SERVED) {
            if (DATABASES_SERVED.add(url)) {
                final Class<?> server = Class.forName("org.h2.tools.Server", true, loader);
                final String key = key();
                final int port = start(server, key, databaseOf(url));
                append(into, new Json().field("database", url).field("url", H2 + "tcp://localhost:" + port + "/"
                        + key).field("user", "sa").field("h2_jar", jarOf(server)).toString());
            }
        }
        return connection;
    }

    // H2's name for the database a URL opens: jdbc:h2:mem:orders;MODE=PostgreSQL opens mem:orders
    static String databaseOf(final String url) {
        final String path = url.substring(H2.length());
        final int settings = path.indexOf(';');
        return settings < 0 ? path : path.substring(0, settings);
    }

    private static int start(final Class<?> server, final String key, final String database)
            throws ReflectiveOperationException {
        final Object tcp = server.getMethod("createTcpServer", String[].class).invoke(null,
                (Object) new String[] {"-tcpPort", "0", "-tcpDaemon", "-ifExists", "-key", key, database});
        server.getMethod("start").invoke(tcp);
        return (Integer) server.getMethod("getPort").invoke(tcp);
    }

    // The jar H2 was loaded from, so the explorer loads the same H2; empty where its class loader doesn't say
    private static String jarOf(final Class<?> server) {
        final CodeSource source = server.getProtectionDomain().getCodeSource();
        try {
            return source == null ? "" : new File(source.getLocation().toURI()).getPath();
        } catch (URISyntaxException | IllegalArgumentException unreadable) {
            return "";
        }
    }

    private static String key() {
        final byte[] bytes = new byte[16];
        KEYS.nextBytes(bytes);
        final StringBuilder key = new StringBuilder("airgap");
        for (final byte each : bytes) {
            key.append(Integer.toHexString((each & 0xff) | 0x100).substring(1));
        }
        return key.toString();
    }

    private static void append(final Path into, final String line) throws IOException {
        Files.write(into, (line + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }
}
