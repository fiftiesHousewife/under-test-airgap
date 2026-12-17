package io.github.fiftieshousewife.airgap.testbench.explore.tabledata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A request meets the first data written out for a table during it, or else the last written out before it, unless a
// request wrote the table after that; a table never written out is at its reference data, and names none. The folder
// is made afresh as the explorer starts.
class TableStatesTest {

    private static final List<String> NONE = Collections.emptyList();

    private static void logged(final Path log, final String table, final String data) throws IOException {
        Files.write(log, ("{\"table\":\"" + table + "\",\"data\":\"shop/" + table + "/" + data + "\"}\n")
                .getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    @Test
    void meetsTheFirstDataWrittenOutInARequestOrTheLastBefore(@TempDir final Path folder) throws IOException {
        Files.createDirectories(folder.resolve("calls-data/old"));
        final TableStates states = TableStates.fromNow(folder.resolve("calls-sql.jsonl").toFile());
        final Path log = folder.resolve("calls-data.jsonl");
        logged(log, "orders", "a");
        logged(log, "orders", "b");
        states.gained();
        final String first = String.join(" ", states.metBy(Arrays.asList("orders", "clients"), NONE));
        logged(log, "clients", "c");
        states.gained();
        assertAll(
                () -> assertThat(first).isEqualTo("shop/orders/a"),
                () -> assertThat(states.metBy(Arrays.asList("orders", "clients"), NONE))
                        .containsExactly("shop/clients/c", "shop/orders/b"),
                () -> assertThat(folder.resolve("calls-data")).isEmptyDirectory());
    }

    @Test
    void meetsATableWrittenOutInARequestThatNamedNoStatementOfIt(@TempDir final Path folder) throws IOException {
        final TableStates states = TableStates.fromNow(folder.resolve("calls-sql.jsonl").toFile());
        logged(folder.resolve("calls-data.jsonl"), "messages", "m");
        states.gained();
        assertThat(states.metBy(Arrays.asList("groups"), NONE)).containsExactly("shop/messages/m");
    }

    @Test
    void meetsTheSchemasChangesSoFarInEachRequestAfter(@TempDir final Path folder) throws IOException {
        final TableStates states = TableStates.fromNow(folder.resolve("calls-sql.jsonl").toFile());
        final Path log = folder.resolve("calls-data.jsonl");
        Files.write(log, ("{\"table\":\"~schema\",\"data\":\"shop/~schema@0\"}\n"
                + "{\"table\":\"~schema\",\"data\":\"shop/~schema@1\"}\n").getBytes(StandardCharsets.UTF_8));
        states.gained();
        final Set<String> making = states.metBy(NONE, NONE);
        states.gained();
        assertAll(
                () -> assertThat(making).containsExactly("shop/~schema@0"),
                () -> assertThat(states.metBy(NONE, NONE)).containsExactly("shop/~schema@1"));
    }

    @Test
    void leavesOutATableWrittenSinceItsLastWriteOutAsThatStateIsOlder(@TempDir final Path folder) throws IOException {
        final TableStates states = TableStates.fromNow(folder.resolve("calls-sql.jsonl").toFile());
        final Path log = folder.resolve("calls-data.jsonl");
        logged(log, "charts", "empty");
        states.gained();
        final Set<String> creating = states.metBy(Arrays.asList("charts"), Arrays.asList("charts"));
        states.gained();
        final Set<String> stale = states.metBy(Arrays.asList("charts"), NONE);
        logged(log, "charts", "one");
        states.gained();
        assertAll(
                () -> assertThat(creating).containsExactly("shop/charts/empty"),
                () -> assertThat(stale).isEmpty(),
                () -> assertThat(states.metBy(Arrays.asList("charts"), NONE)).containsExactly("shop/charts/one"));
    }

    @Test
    void meetsATableWrittenOutAgainAfterTheWriteInTheRequestThatWroteIt(@TempDir final Path folder) throws IOException {
        final TableStates states = TableStates.fromNow(folder.resolve("calls-sql.jsonl").toFile());
        final Path log = folder.resolve("calls-data.jsonl");
        logged(log, "roles", "before");
        logged(log, "roles", "after");
        states.gained();
        final Set<String> creating = states.metBy(Arrays.asList("roles"), Arrays.asList("roles"));
        states.gained();
        assertAll(
                () -> assertThat(creating).containsExactly("shop/roles/before"),
                () -> assertThat(states.metBy(Arrays.asList("roles"), NONE)).containsExactly("shop/roles/after"));
    }

    // A table the explorer wrote with SQL after a request wrote it is met as the explorer wrote it out; and the request
    // that writes it next, its state written out once by the stand-in, still leaves that state out after it
    @Test
    void meetsTheStateTheExplorerWroteOutOfATableItWroteWithSql(@TempDir final Path folder) throws IOException {
        final TableStates states = TableStates.fromNow(folder.resolve("calls-sql.jsonl").toFile());
        final Path log = folder.resolve("calls-data.jsonl");
        logged(log, "buckets", "empty");
        states.gained();
        states.metBy(Arrays.asList("buckets"), Arrays.asList("buckets"));
        Files.write(log, "{\"table\":\"buckets\",\"data\":\"shop/buckets/made\",\"by\":\"explorer\"}\n"
                .getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        states.gained();
        final Set<String> reading = states.metBy(Arrays.asList("buckets"), NONE);
        logged(log, "buckets", "made");
        states.gained();
        final Set<String> writing = states.metBy(Arrays.asList("buckets"), Arrays.asList("buckets"));
        states.gained();
        assertAll(
                () -> assertThat(reading).containsExactly("shop/buckets/made"),
                () -> assertThat(writing).containsExactly("shop/buckets/made"),
                () -> assertThat(states.metBy(Arrays.asList("buckets"), NONE)).isEmpty());
    }
}
