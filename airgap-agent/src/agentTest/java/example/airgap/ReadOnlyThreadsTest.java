package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;

import example.airgap.jdbc.ReadOnlyStatements;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// While a thread may only read, as the explorer's solve's does, the agent blocks each statement it sends that could
// change rows, through a plain statement, a prepared one and a procedure call, and lets its queries through; another
// thread's statements, and the same thread's once the mark ends, are sent as ever
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class ReadOnlyThreadsTest {

    @Test
    void blocksTheMarkedThreadsWritesAndNothingElse(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final String agent = System.getProperty("airgap.test.agent");
        final String output = JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent, "-javaagent:" + agent
                + "=report=" + folder.resolve("calls.jsonl"), "-cp", System.getProperty("java.class.path"),
                ReadOnlyStatements.class.getName()).output;
        assertThat(output).contains("query\tsent", "insert\tblocked", "prepared update\tblocked", "procedure\tblocked",
                "other thread's insert\tsent", "insert after\tsent", "rows\t2");
    }
}
