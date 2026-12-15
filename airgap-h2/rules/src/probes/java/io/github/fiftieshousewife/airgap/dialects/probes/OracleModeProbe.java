package io.github.fiftieshousewife.airgap.dialects.probes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.sql.Connection;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;

// What H2's Oracle mode does with Oracle's everyday SQL on its own, before any rule of ours: what it reads, what it
// refuses, so needs a rule, and where it reads a word otherwise than Oracle does.
class OracleModeProbe {

    @Test
    void readsOraclesEverydaySql() throws SQLException {
        try (Connection oracle = Probe.connect("Oracle")) {
            Probe.run(oracle, "CREATE TABLE books (id NUMBER(10), title VARCHAR2(20 CHAR))");
            Probe.run(oracle, "CREATE SEQUENCE books_seq");
            Probe.run(oracle, "INSERT INTO books VALUES (1, 'dune')");
            assertAll(
                    () -> assertThat(Probe.answer(oracle, "SELECT 1 FROM DUAL")).isEqualTo("1"),
                    () -> assertThat(Probe.answer(oracle, "SELECT books_seq.NEXTVAL FROM DUAL")).isEqualTo("1"),
                    () -> assertThat(Probe.answer(oracle, "SELECT title FROM books WHERE ROWNUM <= 1"))
                            .isEqualTo("dune"),
                    () -> assertThat(Probe.answer(oracle, "SELECT title FROM books FETCH FIRST 1 ROW ONLY"))
                            .isEqualTo("dune"),
                    () -> assertThat(Probe.answer(oracle, "SELECT NVL(NULL, 'x') || DECODE(1, 1, 'y', 'z') FROM DUAL"))
                            .isEqualTo("xy"),
                    () -> assertThat(Probe.answer(oracle, "SELECT id FROM books MINUS SELECT 2 FROM DUAL"))
                            .isEqualTo("1"),
                    () -> assertThat(Probe.answer(oracle, "SELECT CASE WHEN '' IS NULL THEN 'null' END FROM DUAL"))
                            .isEqualTo("null"));
        }
    }

    @Test
    void refusesWhatNeedsARule() throws SQLException {
        try (Connection oracle = Probe.connect("Oracle")) {
            Probe.run(oracle, "CREATE TABLE books (id INT, author_id INT)");
            Probe.run(oracle, "CREATE TABLE authors (id INT, boss_id INT)");
            assertAll(
                    () -> assertThat(Probe.refusal(oracle, "SELECT id FROM books LIMIT 1")).isNotZero(),
                    () -> assertThat(Probe.refusal(oracle, "SELECT TO_NUMBER('12') FROM DUAL")).isNotZero(),
                    () -> assertThat(Probe.refusal(oracle, "SELECT MONTHS_BETWEEN(SYSDATE, SYSDATE) FROM DUAL"))
                            .isNotZero(),
                    () -> assertThat(Probe.refusal(oracle, "SELECT b.id FROM books b, authors a"
                            + " WHERE b.author_id = a.id(+)")).isNotZero(),
                    () -> assertThat(Probe.refusal(oracle, "SELECT id FROM authors START WITH boss_id IS NULL"
                            + " CONNECT BY PRIOR id = boss_id")).isNotZero());
        }
    }

    @Test
    void readsLongAsANumberNotAsText() throws SQLException {
        try (Connection oracle = Probe.connect("Oracle")) {
            Probe.run(oracle, "CREATE TABLE notes (body LONG)");
            assertThat(Probe.answer(oracle, "SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS"
                    + " WHERE TABLE_NAME = 'NOTES'")).isEqualTo("BIGINT");
        }
    }
}
