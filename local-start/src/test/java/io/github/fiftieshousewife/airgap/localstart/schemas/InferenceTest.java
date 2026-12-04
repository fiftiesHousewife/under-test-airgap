package io.github.fiftieshousewife.airgap.localstart.schemas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.RecordedStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedColumn;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A schema is inferred from the record of the SQL an application sent: tables, but not those it makes itself; columns
// in the order read, the key first; types from the strongest evidence (setNull's SQL type, then setters, getters and
// literals, then text bound or compared and LIKE comparisons, then names), widened in a family and asked of a person
// across two; keys from columns compared alone in two statements, or given NULL first by position; identities where
// an INSERT leaves the key out; foreign keys from joins, noted and never made; a column named without its table
// placed, and marked.
class InferenceTest {

    private static final String[] LINES = {
        statement("s1", "SELECT * FROM orders WHERE id = ?", "\"param\""),
        "{\"line\":\"column\",\"id\":\"s1\",\"column\":\"STATUS\",\"read_as\":\"getString\"}",
        "{\"line\":\"column\",\"id\":\"s1\",\"column\":\"id\",\"read_as\":\"getInt\"}",
        "{\"line\":\"column\",\"id\":\"s1\",\"column\":\"code\",\"read_as\":\"getString\"}",
        "{\"line\":\"bound\",\"id\":\"s1\",\"position\":1,\"set_as\":\"setObject(java.lang.Long)\"}",
        statement("s2", "UPDATE orders SET shipped = ?, code = ? WHERE id = ?", "\"param\",\"param\",\"param\""),
        "{\"line\":\"bound\",\"id\":\"s2\",\"position\":1,\"set_as\":\"setNull(93)\"}",
        "{\"line\":\"bound\",\"id\":\"s2\",\"position\":2,\"set_as\":\"setInt\"}",
        statement("s10", "UPDATE orders SET placed = ? WHERE status = ?", "\"param\",\"string\""),
        "{\"line\":\"bound\",\"id\":\"s10\",\"position\":1,\"set_as\":\"setString\"}",
        "{\"line\":\"column\",\"id\":\"s1\",\"column\":\"placed\",\"read_as\":\"getDate\"}",
        statement("s3", "SELECT count(*) FROM orders WHERE note LIKE ? OR kind = ? OR customer_id = ? OR misc IS"
                + " NULL", "\"param\",\"number\",\"param\""),
        "{\"line\":\"bound\",\"id\":\"s3\",\"position\":1,\"set_as\":\"setString\"}",
        statement("s4", "INSERT INTO orders(status, note) VALUES(?, ?)", "\"param\",\"param\""),
        statement("s5", "SELECT o.id, sku FROM orders o JOIN lines l ON l.order_id = o.id", ""),
        statement("s6", "CREATE TABLE audit(id BIGINT)", ""),
        statement("s7", "INSERT INTO audit VALUES(?)", "\"param\""),
        statement("s8", "SELECT book_id, title FROM books WHERE title = ?", "\"string\""),
        statement("s9", "INSERT INTO books VALUES(NULL, ?, ?)", "\"param\",\"param\""),
    };

    private static String statement(final String id, final String sql, final String placeholders) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"sql\":\"" + sql + "\",\"placeholders\":["
                + placeholders + "],\"caller\":\"com.example.Dao.m(Dao.java:1)\"}";
    }

    private static String ddl(final String... lines) {
        return SchemaDdl.of(Inference.of(Recorded.of(Arrays.asList(lines), null)), "mysql");
    }

    @Test
    void infersTypesFromTheStrongestEvidence() {
        final String ddl = ddl(LINES);
        assertAll(
                () -> assertThat(ddl).contains("-- 3 tables, 14 columns, 6 with a type to choose"),
                () -> assertThat(ddl).contains("    shipped timestamp, -- setNull(93)\n"),
                () -> assertThat(ddl).contains("    status varchar(255), -- getString, a string literal\n"),
                () -> assertThat(ddl).contains("    placed date, -- getDate, setString\n"),
                () -> assertThat(ddl).contains("    note varchar(255), -- setString in a LIKE\n"),
                () -> assertThat(ddl).contains("    kind integer, -- a number literal\n"),
                () -> assertThat(ddl).contains("    code varchar(255), -- airgap: choose a type: seen as varchar(255)"
                        + " (getString), integer (setInt); getString, setInt\n"),
                () -> assertThat(ddl).contains("    customer_id bigint, -- airgap: choose a type: only its name"
                        + " suggests bigint; only named\n"),
                () -> assertThat(ddl).contains("    misc varchar(255), -- airgap: choose a type: no evidence of its"
                        + " type; only named\n"),
                () -> assertThat(ddl).doesNotContain("audit"));
    }

    @Test
    void infersKeysIdentitiesAndJoins() {
        final String ddl = ddl(LINES);
        assertAll(
                () -> assertThat(ddl).contains("CREATE TABLE orders (\n    id bigint AUTO_INCREMENT, -- getInt,"
                        + " setObject(java.lang.Long); key: compared alone with a value in the WHERE clause of 2"
                        + " statements\n"),
                () -> assertThat(ddl).contains("    PRIMARY KEY (id)\n);\n"),
                () -> assertThat(ddl).contains("-- airgap: foreign key not created: lines.order_id -> orders.id (a"
                        + " join sent by com.example.Dao.m(Dao.java:1))"),
                () -> assertThat(ddl).contains("    sku varchar(255), -- airgap: choose a type: no evidence of its"
                        + " type; only named; airgap: may be in lines instead"),
                () -> assertThat(ddl).contains("-- airgap: only ever read, so it may be a view; made as a table\n"
                        + "CREATE TABLE lines ("),
                () -> assertThat(ddl).contains("CREATE TABLE books (\n    book_id bigint AUTO_INCREMENT,"),
                () -> assertThat(ddl).contains("    unnamed_3 varchar(255), -- airgap: choose a type: no evidence"),
                () -> assertThat(ddl).contains("-- airgap: an INSERT gives values by position"));
    }

    @Test
    void takesTheTypeOfAColumnReadByTheNameItsResultWasGiven() {
        final String ddl = ddl(statement("h", "select b0_.id as id1_0_, b0_.built as built2_0_, count(*) as n3_"
                + " from bills b0_", ""),
                "{\"line\":\"column\",\"id\":\"h\",\"column\":\"built2_0_\",\"read_as\":\"getTimestamp\"}",
                "{\"line\":\"column\",\"id\":\"h\",\"column\":\"n3_\",\"read_as\":\"getLong\"}");
        assertThat(ddl).contains("-- 1 tables, 2 columns, 1 with a type to choose\n")
                .contains("CREATE TABLE bills (\n    built timestamp, -- getTimestamp\n    id bigint -- airgap:");
    }

    @Test
    void givesAColumnJoinedToAnotherItsTypeAndTheSameMadeUpValue(@TempDir final Path folder) throws IOException {
        final Recorded recorded = Recorded.of(Arrays.asList(statement("j",
                "SELECT z.name FROM zones z JOIN staff s ON z.staff_id = s.id WHERE s.id = ?", "\"param\""),
                "{\"line\":\"bound\",\"id\":\"j\",\"position\":1,\"set_as\":\"setString\"}"), null);
        final InferredSchema schema = Inference.of(recorded);
        final KeptRows none = KeptRows.read(folder.resolve("none.sql").toFile());
        assertAll(
                () -> assertThat(SchemaDdl.of(schema, "mysql")).contains("    staff_id varchar(255) -- a join\n"),
                () -> assertThat(SampleRows.of(schema, none)).contains(
                        "INSERT INTO zones (name, staff_id) VALUES ('airgap', 'airgap');",
                        "INSERT INTO staff (id) VALUES ('airgap');"));
    }

    @Test
    void writesTheSchemaFromTheRecordsFiles(@TempDir final Path folder) throws IOException {
        final Path record = folder.resolve("calls-sql.jsonl");
        Files.write(record, Arrays.asList(LINES), StandardCharsets.UTF_8);
        final Path written = folder.resolve("schema.sql");
        InferSchema.main("postgresql", written.toString(), record.toString());
        assertThat(new String(Files.readAllBytes(written), StandardCharsets.UTF_8))
                .startsWith("-- airgap-schema: dialect=postgresql\n")
                .contains("id bigint GENERATED BY DEFAULT AS IDENTITY,")
                .isEqualTo(SchemaDdl.of(Inference.of(Recorded.read(Collections.singletonList(record))),
                        "postgresql"));
    }

    @Test
    void givesEachLiteralBackForTheCheck() {
        final RecordedStatement statement = new RecordedStatement("SELECT a FROM t WHERE b = ? AND c > ? AND d = ?"
                + " AND e < now() - ?", Arrays.asList("string", "typed:date", "param", "typed:interval"), "x");
        assertThat(statement.checkable()).isEqualTo("SELECT a FROM t WHERE b = 'x' AND c > DATE '2000-01-01' AND d = ?"
                + " AND e < now() - INTERVAL '1' DAY");
    }

    @Test
    void makesEachSequenceTheApplicationTakesValuesFrom() {
        assertThat(ddl(statement("a", "SELECT orders_seq.nextval FROM dual", ""),
                statement("b", "INSERT INTO lines (id) VALUES (NEXT VALUE FOR hr.lines_seq)", "")))
                .contains("CREATE SEQUENCE IF NOT EXISTS hr.lines_seq START WITH 1000;",
                        "CREATE SEQUENCE IF NOT EXISTS orders_seq START WITH 1000;");
    }

    @Test
    void leavesOutATableTheApplicationCreatesEvenOneItsEntitiesMap() {
        final InferredSchema schema = Inference.of(Recorded.of(Arrays.asList(
                statement("a", "CREATE TABLE public.jhi_user (id BIGINT NOT NULL, login VARCHAR(50))", ""),
                statement("b", "SELECT o.id FROM orders o", "")), null), Collections.singletonList(new MappedTable(
                "jhi_user", "its JPA entity, example.User", Collections.singletonList(MappedColumn.builder()
                        .name("login").javaType("java.lang.String").build()))));
        assertThat(schema.getTables()).extracting(InferredTable::getName).containsExactly("orders");
    }
}
