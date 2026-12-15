package io.github.fiftieshousewife.airgap.dialects.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.Arrays;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

// Each query file reads as one statement H2 can prepare, its comments left out; one with parts to fill in is tried by
// its class's own tests
@SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "SQL_INJECTION_JDBC",
        "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING", "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION"},
        justification = "This repo's own query files, prepared on H2 in memory")
class SqlFileTest {

    @Test
    void everyQueryFileWithNoPartsIsOneStatementH2Prepares() throws Exception {
        final File folder = new File(Objects.requireNonNull(SqlFile.class.getResource(
                "queries/")).toURI());
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:queries")) {
            assertAll(Arrays.stream(Objects.requireNonNull(folder.listFiles((ignored, name) -> name.endsWith(".sql"))))
                    .map(file -> file.getName().replace(".sql", ""))
                    .map(name -> (Executable) () -> prepared(connection, name)));
        }
    }

    @Test
    void leavesOutCommentsAndJoinsTheLines() {
        assertThat(SqlFile.statement("-- what it is for\nSELECT 1\n  FROM DUAL\n")).isEqualTo("SELECT 1 FROM DUAL");
    }

    private static void prepared(final Connection connection, final String name) throws Exception {
        final String text = SqlFile.statement(new String(Files.readAllBytes(new File(
                SqlFile.class.getResource("queries/" + name + ".sql")
                        .toURI()).toPath()), StandardCharsets.UTF_8));
        if (!text.contains("{}")) {
            try (PreparedStatement statement = connection.prepareStatement(SqlFile.of(name).toString())) {
                assertThat(statement.getParameterMetaData().getParameterCount()).isNotNegative();
            }
        }
    }
}
