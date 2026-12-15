package io.github.fiftieshousewife.airgap.dialects;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;

// What SQL Server's rules must leave alone: an index whose options hold IGNORE_DUP_KEY = ON, which makes SQL Server
// drop a duplicate row rather than refuse it, keeps its options, so H2 refuses the statement rather than make an index
// that refuses what SQL Server would drop.
class SqlServerRulesTest {

    @Test
    void leavesAnIndexThatIgnoresDuplicateKeysForH2ToRefuse() throws IOException {
        String sql = "CREATE UNIQUE INDEX [ix_codes] ON [codes] ([code]) WITH (IGNORE_DUP_KEY = ON)";
        for (final Rule rule : Dialect.named("sqlserver", null).getRules()) {
            sql = rule.getOnError() == 0 ? rule.applyTo(sql) : sql;
        }
        assertThat(sql).isEqualTo("CREATE UNIQUE INDEX [ix_codes] ON [codes] ([code]) WITH (IGNORE_DUP_KEY = ON)");
    }
}
