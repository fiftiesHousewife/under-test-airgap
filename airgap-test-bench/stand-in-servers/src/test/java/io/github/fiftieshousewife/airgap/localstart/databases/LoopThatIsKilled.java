package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

// Plays the loop for CancelledRunTest: starts a Postgres server as the loop does, holding its input, then waits to be
// killed. The server's folder is its one argument.
@SuppressFBWarnings(value = {"COMMAND_INJECTION", "PATH_TRAVERSAL_IN"},
        justification = "This JVM's own java, on its own class path, in the folder the test made")
public final class LoopThatIsKilled {

    private LoopThatIsKilled() {
    }

    public static void main(final String... arguments) throws IOException, InterruptedException {
        new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-cp",
                System.getProperty("java.class.path"), PostgresServer.class.getName(), arguments[0], "orders")
                .redirectErrorStream(true).redirectOutput(new File(arguments[0] + ".log")).start();
        TimeUnit.MINUTES.sleep(10);
    }
}
