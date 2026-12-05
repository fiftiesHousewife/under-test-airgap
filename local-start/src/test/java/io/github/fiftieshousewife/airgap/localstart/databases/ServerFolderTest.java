package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Each Postgres server holds a folder of its own, and a folder nobody holds is emptied before it is used again. */
class ServerFolderTest {

    @Test
    void twoServersForTheSameSystemAtOnceUseDifferentFoldersAndLogs(@TempDir final Path loop)
            throws IOException, InterruptedException {
        try (ServerFolder first = ServerFolder.free(loop.toFile(), "orders");
                ServerFolder second = ServerFolder.free(loop.toFile(), "orders")) {
            assertAll(
                    () -> assertThat(first.getFolder()).isEqualTo(loop.resolve("postgres-orders").toFile()),
                    () -> assertThat(first.getLog()).isEqualTo(loop.resolve("postgres-orders.log").toFile()),
                    () -> assertThat(second.getFolder()).isEqualTo(loop.resolve("postgres-orders-2").toFile()),
                    () -> assertThat(second.getLog()).isEqualTo(loop.resolve("postgres-orders-2.log").toFile()));
        }
    }

    @Test
    void aFolderIsUsedAgainOnceItsServerHasGoneWithWhatThatServerLeftRemoved(@TempDir final Path loop)
            throws IOException, InterruptedException {
        final File left = loop.resolve("postgres-orders/data/base/1").toFile();
        final File server = loop.resolve("postgres-orders/" + PostgresServer.SERVER_FILE).toFile();
        ServerFolder.free(loop.toFile(), "orders").close();
        Files.createDirectories(left.getParentFile().toPath());
        Files.write(left.toPath(), "rows".getBytes(StandardCharsets.UTF_8));
        Files.write(server.toPath(), "port=1".getBytes(StandardCharsets.UTF_8));

        try (ServerFolder again = ServerFolder.free(loop.toFile(), "orders")) {
            assertAll(
                    () -> assertThat(again.getFolder()).isEqualTo(loop.resolve("postgres-orders").toFile()),
                    () -> assertThat(again.getFolder()).isDirectory(),
                    () -> assertThat(new File(again.getFolder(), "data")).doesNotExist(),
                    () -> assertThat(server).doesNotExist());
        }
    }
}
