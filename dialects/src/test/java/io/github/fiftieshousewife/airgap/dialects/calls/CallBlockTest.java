package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// An Oracle anonymous block of several calls, as an application sends to set an audit context on each connection,
// runs each call's stub in turn, each given the values set at its own placeholders; a call with no stub fails the
// block, naming it; and a block holding anything but calls, or a single call, isn't read as a block of calls
class CallBlockTest {

    private static final String BLOCK = "BEGIN\n  ctx.set_context('MODULE_NAME', ?);\n  ctx.set_client(?, ?);\nEND;";
    private static final String STUBS = String.join("\n", "procedure\tctx.set_context", "parameter\tname\tin",
            "parameter\tvalue\tin", "case", "when\tname\tMODULE_NAME", "when\tvalue\tprisons",
            "procedure\tctx.set_client", "parameter\tuser_id\tin", "parameter\tcaseload\tin", "case",
            "when\tuser_id\tairgap", "when\tcaseload\tMDI");

    private static Connection standIn(final Path folder, final String stubs) throws Exception {
        final Path file = Files.write(folder.resolve("stubs.txt"), stubs.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(CallBlockTest.class.getClassLoader(),
                Dialect.named("oracle", null).withStubs(file.toFile())).connect("blocks", new Properties());
    }

    @Test
    void runsEachCallsStubWithTheValuesSetAtItsOwnPlaceholders(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder, STUBS);
                PreparedStatement block = connection.prepareStatement(BLOCK)) {
            block.setString(1, "prisons");
            block.setString(2, "airgap");
            block.setString(3, "MDI");
            assertAll(
                    () -> assertThat(block.execute()).isFalse(),
                    () -> assertThat(block.executeUpdate()).isZero());
        }
    }

    @Test
    void failsNamingACallInTheBlockWithNoStub(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder, STUBS.substring(0, STUBS.indexOf("procedure\tctx.set_client")));
                PreparedStatement block = connection.prepareStatement(BLOCK)) {
            block.setString(1, "prisons");
            assertThatThrownBy(block::execute).isInstanceOf(SQLException.class)
                    .hasMessageContaining("no stub for ctx.set_client");
        }
    }

    @Test
    void readsOnlyABlockOfTwoOrMoreCallsAndNothingElse() {
        final CallBlock block = CallBlock.of("begin a.b('x;y', ?); c(?, 'it''s', ?); d; end");
        assertAll(
                () -> assertThat(block.getCalls()).extracting(CallText::getProcedure).containsExactly("a.b", "c", "d"),
                () -> assertThat(block.getCalls().get(1).getArguments()).containsExactly("?", "'it''s'", "?"),
                () -> assertThat(block.placeholdersBefore(2)).isEqualTo(3),
                () -> assertThat(CallBlock.of("BEGIN a(?); END;")).isNull(),
                () -> assertThat(CallBlock.of("BEGIN a(?); COMMIT; END;")).isNull(),
                () -> assertThat(CallBlock.of("BEGIN a(?); x := 1; END;")).isNull(),
                () -> assertThat(CallBlock.of("SELECT 1 FROM dual")).isNull());
    }
}
