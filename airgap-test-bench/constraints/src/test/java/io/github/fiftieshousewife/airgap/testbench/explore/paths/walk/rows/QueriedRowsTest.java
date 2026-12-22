package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Approvals;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.PendingRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.sql.SQLException;
import java.util.Collections;
import java.util.OptionalInt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class QueriedRowsTest {

    private static final Sql PENDING = Sql.name("PENDING");
    private static final Sql ENTITY = Sql.name("ENTITY");
    private static final String AT_THE_CALL = Approvals.class.getName() + ".create(Approvals.java:26)";
    private static final String ELSEWHERE = Approvals.class.getName() + ".create(Approvals.java:23)";
    private static final CallTo FIND = CallTo.builder()
            .owner(Type.getInternalName(PendingRepository.class))
            .name("findPending")
            .descriptor("(Ljava/lang/String;)Ljava/util/Optional;")
            .arguments(Collections.emptyList())
            .build();
    private DbRows rows;

    @BeforeEach
    void openPending() throws SQLException {
        rows = new DbRows(WalkFixtures::walker);
        rows.open("jdbc:h2:mem:walk-queried-rows;DB_CLOSE_DELAY=-1");
        DbRowsTest.run(rows, Sql.of("CREATE TABLE {} ({} VARCHAR(20))", PENDING, ENTITY),
                Sql.of("INSERT INTO {} VALUES ({})", PENDING, Sql.text("PRODUCT")));
    }

    @AfterEach
    void closePending() throws SQLException {
        DbRowsTest.run(rows, Sql.of("DROP TABLE {}", PENDING));
        rows.close();
    }

    private OptionalInt found(final String caller, final String entity) {
        final String lookup = Sql.of("SELECT {} FROM {} WHERE {} = ?", ENTITY, PENDING, ENTITY).toString();
        final RecordedQuery q = new RecordedQuery(caller, lookup, Collections.singletonList(entity));
        return new QueriedRows(WalkFixtures.walker(), Collections.singletonList(q), rows.db).of(FIND);
    }

    @Test
    @DisplayName("The query recorded at the call is run again with its values, and no query recorded elsewhere")
    void runsTheQueryRecordedAtTheCall() {
        assertAll(
                () -> assertThat(found(AT_THE_CALL, "PRODUCT")).hasValue(1),
                () -> assertThat(found(AT_THE_CALL, "CLIENT")).hasValue(0),
                () -> assertThat(found(ELSEWHERE, "PRODUCT")).isEmpty());
    }
}
