package io.github.fiftieshousewife.airgap.localstart.schemas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Collections;
import liquibase.Scope;
import liquibase.command.CommandScope;
import liquibase.command.core.UpdateCommandStep;
import liquibase.command.core.helpers.DbUrlConnectionArgumentsCommandStep;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.DirectoryResourceAccessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// An inferred schema is also written as a Liquibase changelog: a changeset for each schema and table, each with its
// rollback, and the made-up rows in a changeset of their own, given a context a run can leave out; Liquibase runs it on
// a real Postgres.
@SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "SQL_INJECTION_JDBC"},
        justification = "Liquibase's command API throws Exception; the SQL is the test's own")
@Tag("no-sandbox")
class SchemaChangelogTest {

    private static final InferredSchema SCHEMA = Inference.of(Recorded.of(Arrays.asList(
            statement("s1", "SELECT id, name FROM shop.owners WHERE id = ?"),
            "{\"line\":\"bound\",\"id\":\"s1\",\"position\":1,\"set_as\":\"setLong\"}",
            "{\"line\":\"column\",\"id\":\"s1\",\"column\":\"name\",\"read_as\":\"getString\"}",
            statement("s2", "INSERT INTO pets(name, owner_id) VALUES(?, ?)")), null));

    private static String statement(final String id, final String sql) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"sql\":\"" + sql + "\",\"placeholders\":[],"
                + "\"caller\":\"com.example.Dao.m(Dao.java:1)\"}";
    }

    private static String changelog() throws IOException {
        return SchemaChangelog.of(SCHEMA, "postgresql", SampleRows.of(SCHEMA, KeptRows.read(null)));
    }

    @Test
    void writesAChangesetForEachSchemaAndTableAndTheMadeUpRowsApart() throws IOException {
        final String changelog = changelog();
        assertAll(
                () -> assertThat(changelog).startsWith("-- liquibase formatted sql\n"),
                () -> assertThat(changelog).contains("-- changeset airgap:schema-shop\nCREATE SCHEMA IF NOT EXISTS"
                        + " shop;\n-- rollback DROP SCHEMA shop;\n"),
                () -> assertThat(changelog).contains("-- changeset airgap:pets\n").contains("CREATE TABLE pets (")
                        .contains("-- rollback DROP TABLE pets;\n"),
                () -> assertThat(changelog).contains("-- changeset airgap:made-up-rows context:"
                        + SchemaChangelog.ROWS_CONTEXT + "\n").endsWith("-- rollback DELETE FROM shop.owners;\n"));
    }

    @Test
    void liquibaseRunsItOnARealPostgres(@TempDir final Path folder) throws Exception {
        Files.write(folder.resolve("changelog.sql"), changelog().getBytes(StandardCharsets.UTF_8));
        System.setProperty("liquibase.analytics.enabled", "false");
        try (EmbeddedPostgres postgres = EmbeddedPostgres.start();
                Connection connection = postgres.getPostgresDatabase().getConnection()) {
            update(connection, folder);
            assertThat(firstOf(connection, "select (select count(*) from shop.owners) || ','"
                    + " || (select count(*) from pets) || ',' || (select count(*) from databasechangelog)"))
                    .isEqualTo("1,1,4");
        }
    }

    @SuppressWarnings("try")
    private static void update(final Connection connection, final Path folder) throws Exception {
        final Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connection));
        try (DirectoryResourceAccessor accessor = new DirectoryResourceAccessor(folder.toFile())) {
            Scope.child(Collections.singletonMap(Scope.Attr.resourceAccessor.name(), accessor),
                    () -> new CommandScope(UpdateCommandStep.COMMAND_NAME)
                            .addArgumentValue(DbUrlConnectionArgumentsCommandStep.DATABASE_ARG, database)
                            .addArgumentValue(UpdateCommandStep.CHANGELOG_FILE_ARG, "changelog.sql").execute());
        }
    }

    private static String firstOf(final Connection connection, final String sql) throws Exception {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            return rows.next() ? rows.getString(1) : "";
        }
    }
}
