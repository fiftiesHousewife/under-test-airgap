package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.Dialects;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A system H2 stands in for in its dialect is named, by each of its host and port addresses and its dialect, in the
 * redirects the agent reads beside the report, with its schema file where the loop infers one; the start gets H2 on its
 * class path, unless it has it, fetched and checked like the Postgres stand-in's jars.
 */
class DialectStandInsTest {

    private static final String BILLING = "{\"systems\": [{\"id\": \"billing-db\", \"addresses\": "
            + "[\"db.PRD.example.invalid:5432\", \"jdbc:postgresql://db.prd.example.invalid:5432/billing_tenants\"],"
            + " \"approach\": \"h2-in-dialect\"}, {\"id\": \"rates\","
            + " \"addresses\": [\"https://rates.example.invalid\"], \"approach\": \"recorded-responses\"}]}";

    @TempDir
    Path folder;

    private static ExternalSystem system(final String... addresses) {
        return ExternalSystem.builder().id("db").addresses(Arrays.asList(addresses)).build();
    }

    private List<String> redirects() throws IOException {
        return Files.readAllLines(folder.resolve("bootRun/jdbc-redirects.txt"), StandardCharsets.UTF_8);
    }

    @Test
    void namesEachHostAndPortWithItsDialectBesideTheReport() throws IOException {
        final File report = folder.resolve("bootRun/calls.jsonl").toFile();
        final SchemaFiles schemas = new SchemaFiles(folder.toFile(), report.getParentFile());
        final boolean any = DialectStandIns.writeRedirects(LocalStartSettings.parse(BILLING, folder.toFile()),
                report, schemas);
        final List<String> billing = redirects();
        DialectStandIns.writeRedirects(LocalStartSettings.parse(BILLING.replace("\"h2-in-dialect\"}",
                "\"h2-in-dialect\", \"schema\": \"infer\"}"), folder.toFile()), report, schemas);
        final String schema = folder.resolve("bootRun/schemas/billing-db.sql").toFile().getAbsolutePath();
        assertAll(
                () -> assertThat(any).isTrue(),
                () -> assertThat(billing).containsExactly("db.prd.example.invalid 5432 postgresql",
                        "billing-db.airgap.invalid 5432 postgresql"),
                () -> assertThat(redirects()).containsExactly("db.prd.example.invalid 5432 postgresql " + schema,
                        "billing-db.airgap.invalid 5432 postgresql " + schema),
                () -> assertThat(DialectStandIns.writeRedirects(LocalStartSettings.parse("{}", folder.toFile()),
                        report, schemas)).as("no system stands in so").isFalse());
    }

    @Test
    void knowsTheDialectByTheUrlsSchemeOrTheDatabasesPort() {
        assertAll(
                () -> assertThat(Dialects.of(system("jdbc:postgresql://db.example.invalid/orders")))
                        .isEqualTo("postgresql"),
                () -> assertThat(Dialects.of(system("db.example.invalid:5432"))).isEqualTo("postgresql"),
                () -> assertThat(Dialects.of(system("db.example.invalid:15432"))).isNull(),
                () -> assertThat(Dialects.of(system("jdbc:mysql://db.example.invalid/library")))
                        .isEqualTo("mysql"),
                () -> assertThat(Dialects.of(system("db.example.invalid:3306"))).isEqualTo("mysql"),
                () -> assertThat(DialectStandIns.redirects(system("jdbc:mysql:///bos?characterEncoding=utf-8",
                        "jdbc:mysql://:3307/shop", "jdbc:mysql://Shop.example.invalid/shop"), null))
                        .containsExactly("localhost 3306 mysql", "localhost 3307 mysql",
                                "shop.example.invalid 3306 mysql"),
                () -> assertThat(DialectStandIns.redirects(system("jdbc:postgresql://db.example.invalid/orders"), null))
                        .containsExactly("db.example.invalid 5432 postgresql"),
                () -> assertThatThrownBy(() -> DialectStandIns.redirects(system(
                        "jdbc:db2://db.example.invalid:50000/orders"), null)).isInstanceOf(IOException.class)
                        .hasMessageContaining("no database whose dialect"));
    }

    @Test
    void knowsSqlServerByItsUrlOrPortAndSybaseByItsUrlAlone() {
        assertAll(
                () -> assertThat(Dialects.of(system("jdbc:sqlserver://db.example.invalid:1433;databaseName=x")))
                        .isEqualTo("sqlserver"),
                () -> assertThat(Dialects.of(system("db.example.invalid:1433"))).isEqualTo("sqlserver"),
                () -> assertThat(Dialects.of(system("jdbc:sybase:Tds:db.example.invalid:5000/x"))).isEqualTo("sybase"),
                () -> assertThat(Dialects.of(system("jdbc:jtds:sybase://db.example.invalid:5000/x")))
                        .isEqualTo("sybase"),
                () -> assertThat(Dialects.of(system("db.example.invalid:5000"))).isNull());
    }

    @Test
    void knowsOraclesAddressesAsTheAgentReadsThem() {
        assertAll(
                () -> assertThat(Dialects.of(system("jdbc:oracle:thin:@db.example.invalid:1521:XE")))
                        .isEqualTo("oracle"),
                () -> assertThat(Dialects.of(system("db.example.invalid:1521"))).isEqualTo("oracle"),
                () -> assertThat(DialectStandIns.redirects(system("jdbc:oracle:thin:@DB.example.invalid:1521:XE",
                        "jdbc:oracle:thin:@//db.example.invalid:1522/hr"), null))
                        .containsExactly("db.example.invalid 1521 oracle", "db.example.invalid 1522 oracle"));
    }

    @Test
    void putsH2OnTheClassPathOnlyWhereItIsntAndOnlyTheJarItWasBuiltWith() throws IOException {
        final List<String> has = Arrays.asList("java", "-cp", "app.jar:h2-2.5.252.jar", "Main");
        final File other = Files.write(folder.resolve("h2-2.5.252.jar"), new byte[] {1}).toFile();
        final ServerLibraries fetched = (ignoredCoordinates, ignoredLeftOut) -> Collections.singletonList(other);
        assertAll(
                () -> assertThat(DialectStandIns.withH2(has, fetched)).isSameAs(has),
                () -> assertThatThrownBy(() -> DialectStandIns.withH2(Arrays.asList("java", "-cp",
                        "app.jar:spring-security-oauth2-jose-7.0.jar", "Main"), fetched)).as("oauth2- isn't H2")
                        .isInstanceOf(IOException.class),
                () -> assertThat(DialectStandIns.withH2(Arrays.asList("java", "Main"), fetched))
                        .containsExactly("java", "Main"),
                () -> assertThatThrownBy(() -> DialectStandIns.withH2(Arrays.asList("java", "-cp", "app.jar", "Main"),
                        fetched)).isInstanceOf(IOException.class).hasMessageContaining("h2-2.5.252.jar"));
    }
}
