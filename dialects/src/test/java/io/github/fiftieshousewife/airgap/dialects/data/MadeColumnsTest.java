package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.sql.Connection;
import java.sql.DriverManager;
import org.junit.jupiter.api.Test;

// A table's made columns, in H2 in PostgreSQL's mode: its keys, then its dates, times and UUIDs, then its text columns
// every value of which in the rows met is a UUID; a text column holding any other value, or none, isn't made
class MadeColumnsTest {

    @Test
    void namesTheKeysTheDatesAndTimesTheRandomIdsAndTheSaltedHashes() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                "jdbc:h2:mem:made;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")) {
            final Database database = new DirectDatabase(connection);
            database.run(Sql.of("create table clients (id integer primary key, name varchar(9), born date,"
                    + " seen timestamp, paid numeric(9, 2), token uuid, idempotency_key varchar(50), code varchar(50),"
                    + " note varchar(50), password varchar(99))"));
            database.run(Sql.of("create table met as select * from clients with no data"));
            database.run(Sql.of("insert into met (id, name, idempotency_key, code, password) values"
                    + " (1, 'a', '727d886f-c2ca-4bec-a209-0bf8f84a55e7', '727d886f-c2ca-4bec-a209-0bf8f84a55e7',"
                    + " '{SHA-256}5787039480429368bf94'),"
                    + " (2, 'b', 'A27D886F-C2CA-4BEC-A209-0BF8F84A55E8', 'not-a-uuid',"
                    + " '{bcrypt}$2a$10$UrMdwd1UVR7g761Z')"));
            assertThat(MadeColumns.of(database, "clients", Sql.name("met")))
                    .isEqualTo("id,born,seen,token,idempotency_key,password");
        }
    }
}
