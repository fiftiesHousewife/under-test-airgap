package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Accounts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class DbRowsTest {

    private static final Sql ACCOUNTS = Sql.name("M_ACCOUNT");
    private DbRows rows;

    @BeforeEach
    void openAccounts() throws SQLException {
        rows = new DbRows(WalkFixtures::walker);
        rows.open("jdbc:h2:mem:walk-db-rows;DB_CLOSE_DELAY=-1");
        run(rows, Sql.of("CREATE TABLE {} ({} BIGINT PRIMARY KEY)", ACCOUNTS, Sql.name("ID")), added(7), added(9));
    }

    @AfterEach
    void closeAccounts() throws SQLException {
        run(rows, Sql.of("DROP TABLE {}", ACCOUNTS));
        rows.close();
    }

    @Test
    @DisplayName("A repository's lookup offers the ids its entity's table holds")
    void offersTheIdsTheTableHolds() {
        assertThat(idsOfferedBy(Accounts.AccountRepository.class)).containsExactly(7L, 9L);
    }

    @Test
    @DisplayName("A wrapper's lookup offers the ids of the repository it holds in a field")
    void offersTheIdsOfAWrappedRepository() {
        assertThat(idsOfferedBy(Accounts.AccountRepositoryWrapper.class)).containsExactly(7L, 9L);
    }

    @Test
    @DisplayName("A row made after one solve is offered in the next")
    void offersARowMadeAfterAnEarlierSolve() throws SQLException {
        idsOfferedBy(Accounts.AccountRepository.class);
        run(rows, added(11));
        rows.idsByTable.clear();
        assertThat(idsOfferedBy(Accounts.AccountRepository.class)).containsExactly(7L, 9L, 11L);
    }

    @Test
    @DisplayName("A lookup on a repository held in one of several beans' fields, chosen at run time, finds rows")
    void findsThroughARepositoryInOneOfSeveralFields() {
        final Term held = new Merge(Arrays.asList(
                new FieldRead("accounts", new Param(1)),
                new FieldRead("accounts", new Param(2))));
        assertThat(rows.isFind(CallTo.builder()
                        .owner(Type.getInternalName(Accounts.AccountRepository.class))
                        .name("findById")
                        .descriptor("(J)Ljava/util/Optional;")
                        .receiver(held)
                        .arguments(Collections.singletonList(new Const(1L)))
                        .build()))
                .isTrue();
    }

    private List<Object> idsOfferedBy(final Class<?> repository) {
        return rows.idsIn(CallTo.builder()
                .owner(Type.getInternalName(repository))
                .name("findById")
                .descriptor("(J)Ljava/util/Optional;")
                .receiver(null)
                .arguments(Collections.singletonList(new Const(1L)))
                .build(), 0);
    }

    private static Sql added(final long id) {
        return Sql.of("INSERT INTO {} VALUES ({})", ACCOUNTS, Sql.number(id));
    }

    @SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
            justification = "Test code: each statement is built by Sql from constants")
    static void run(final DbRows on, final Sql... statements) throws SQLException {
        try (Statement s = on.db.createStatement()) {
            for (final Sql sql : statements) {
                s.execute(sql.toString());
            }
        }
    }
}
