package io.github.fiftieshousewife.airgap.dialects.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each statement is checked against the schema on a new stand-in in the dialect's mode: one that makes, changes or
// drops a table is run, in order, so later statements see it, but nothing else is, a Java alias not either, and one
// that would run code, reach files or a URL is refused before H2 sees it; every other
// is prepared, never run; each is written with H2's code and its message, the statement it quotes left out, under H2's
// version; one the stand-in skipped rather than gave H2 is written as skipped, with why, never as compiling; and a call
// a stub answers as stubbed, with its procedure, where one with no stub names the procedure as needing one.
class StatementCheckTest {

    private static final String REFUSED = "refused by the stand-in: a function made of java.lang.Runtime.exec, which"
            + " starts programs, loads code, or reaches files or the network";

    private static List<String> checked(final Path schema, final Path statements) throws Exception {
        final Path checked = schema.resolveSibling("checked.tsv");
        StatementCheck.main("mysql", "-", schema.toString(), statements.toString(), checked.toString());
        return Files.readAllLines(checked, StandardCharsets.UTF_8);
    }

    @Test
    void preparesEachStatementAgainstTheSchemaAndRunsThoseThatChangeIt(@TempDir final Path folder) throws Exception {
        final Path schema = folder.resolve("library.sql");
        Files.write(schema, ("CREATE TABLE book_info (\n    book_id bigint, -- a key; seen twice\n"
                + "    name varchar(255)\n);\n").getBytes(StandardCharsets.UTF_8));
        final Path statements = folder.resolve("statements.tsv");
        Files.write(statements, Arrays.asList("a\tSELECT name FROM book_info WHERE book_id = ?",
                "b\tSELECT isbn FROM book_info", "c\tCREATE TABLE audit(id BIGINT)", "d\tINSERT INTO audit VALUES(?)",
                "e\tSELECT * FROM class_info", "f\tDELETE FROM book_info",
                "g\tCREATE ALIAS SHELL FOR 'java.lang.Runtime.exec'", "h\tCALL SHELL(?)",
                "i\tUPDATE book_info SET name = no_such_function(name)"), StandardCharsets.UTF_8);
        final List<String> lines = checked(schema, statements);
        assertAll(
                () -> assertThat(lines.get(0)).matches("2\\.\\d+\\.\\d+"),
                () -> assertThat(lines.subList(1, lines.size())).containsExactly("a\t0\t",
                        "b\t42122\tColumn \"isbn\" not found", "c\t0\t", "d\t0\t",
                        "e\t42102\tTable \"class_info\" not found", "f\t0\t", "g\t-1\t" + REFUSED,
                        "h\t90022\tFunction \"shell\" not found",
                        "i\tskipped\tskipped after H2 rejected it, while the table it changes has no rows"));
    }

    @Test
    void writesACallOrBlockStubsAnswerAsStubbedAndNamesOneWithNoStub(@TempDir final Path folder) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), Arrays.asList("procedure\tbilling.post",
                "parameter\tid\tin", "case"), StandardCharsets.UTF_8);
        final Path statements = Files.write(folder.resolve("statements.tsv"), Arrays.asList(
                "a\t{call billing.post(?)}", "b\tEXEC billing.post ?", "c\t{call billing.other(?)}",
                "d\tBEGIN billing.post(?); billing.post(?); END;", "e\tBEGIN billing.post(?); billing.other(?); END;"),
                StandardCharsets.UTF_8);
        final Path checked = folder.resolve("checked.tsv");
        StatementCheck.main("sqlserver", "-", "-", statements.toString(), checked.toString(), stubs.toString());
        final List<String> lines = Files.readAllLines(checked, StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(lines.subList(1, 3)).containsExactly("a\tstubbed\tbilling.post",
                        "b\tstubbed\tbilling.post"),
                () -> assertThat(lines.get(3)).isEqualTo("c\t90022\tno stub for billing.other in"
                        + " testing/airgap-procedures/"),
                () -> assertThat(lines.subList(4, 6)).containsExactly("d\tstubbed\tbilling.post",
                        "e\t90022\tno stub for billing.other in testing/airgap-procedures/"));
    }
}
