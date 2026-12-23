package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.testbench.servers.StandInServers;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.h2.Driver;
import org.h2.tools.Server;

// The small lending API's tables served over H2's TCP server, and listed beside its SQL record as the agent lists a
// stand-in's, so the creates read and make rows in it as in a real application's stand-in database; and its mail
// server, the loop's mail stand-in (see LendingMail)
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The jar H2 is loaded from")
public final class LendingDatabase {

    private final Server server;
    private final StandInServers mail;

    private LendingDatabase(final Server server, final StandInServers mail) {
        this.server = server;
        this.mail = mail;
    }

    public static LendingDatabase served(final SmallLending lending, final Path folder) throws IOException {
        return served(lending.databaseName(), folder);
    }

    // The database in memory of the name served, as LendingTables names its databases
    public static LendingDatabase served(final String database, final Path folder) throws IOException {
        try {
            final Server server = Server.createTcpServer("-tcpPort", "0", "-tcpDaemon", "-ifExists", "-key",
                    "airgapkey", "mem:" + database).start();
            listed(folder, database, server.getPort());
            return new LendingDatabase(server, LendingMail.servedIn(folder));
        } catch (SQLException unserved) {
            throw new IOException(unserved);
        }
    }

    // The tries the explorer logged, exploring the API with its database served for the run
    static List<Map<?, ?>> explored(final SmallLending lending, final Path folder)
            throws IOException, InterruptedException {
        final LendingDatabase database = served(lending, folder);
        try {
            TestApplications.explore(folder, null, lending);
        } finally {
            database.stop();
        }
        return TestApplications.tries(folder);
    }

    public void stop() {
        server.stop();
        mail.close();
    }

    // The database in the file the agent writes beside its SQL record for each stand-in it serves
    private static void listed(final Path folder, final String name, final int port) throws IOException {
        final String jar;
        try {
            jar = new File(Driver.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
        } catch (URISyntaxException unread) {
            throw new IOException(unread);
        }
        Files.write(folder.resolve("calls-h2-servers.jsonl"), Collections.singletonList(String.format(Locale.ROOT,
                "{\"database\":\"jdbc:h2:mem:%s;MODE=PostgreSQL\",\"url\":\"jdbc:h2:tcp://localhost:%d/airgapkey\","
                        + "\"user\":\"sa\",\"h2_jar\":\"%s\"}", name, port, jar)), StandardCharsets.UTF_8);
    }
}
