package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The files the loop reads and writes: a value with a backslash, a line break or a character outside ASCII reads back
// exactly, adding no setting; and a report line cut off when a start was stopped is no call.
class LocalStartFilesTest {

    @Test
    void writesEachSettingSoItReadsBackExactly(@TempDir final Path folder) throws IOException {
        final String value = "jdbc:h2:file:C:\\data\\orders;x=1\nspring.profiles.active=prod é";
        ProfileFile.write(folder.resolve("p.properties").toFile(), Collections.singletonMap("a key=b",
                new StandIn(" " + value, "stands in for\nevil=1")));
        final Properties read = new Properties();
        try (InputStream in = Files.newInputStream(folder.resolve("p.properties"))) {
            read.load(in);
        }

        assertAll(
                () -> assertThat(read.stringPropertyNames()).containsExactly("a key=b"),
                () -> assertThat(read.getProperty("a key=b")).isEqualTo(" " + value));
    }

    @Test
    void takesALineCutOffPartWayThroughForNoCall(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("calls.jsonl"), ("{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\","
                + "\"outcome\":\"refused\"}\n{\"kind\":\"tcp\",\"tar").getBytes(StandardCharsets.UTF_8));

        assertThat(RefusedCall.in(folder.resolve("calls.jsonl").toFile())).hasSize(1);
    }
}
