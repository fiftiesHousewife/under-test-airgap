package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class RecordedStatementTest {

    @Test
    void givesEachLiteralBackForTheCheck() {
        final RecordedStatement statement = new RecordedStatement("SELECT a FROM t WHERE b = ? AND c > ? AND d = ?"
                + " AND e < now() - ?", Arrays.asList("string", "typed:date", "param", "typed:interval"), "x");
        assertThat(statement.checkable()).isEqualTo("SELECT a FROM t WHERE b = 'x' AND c > DATE '2000-01-01' AND d = ?"
                + " AND e < now() - INTERVAL '1' DAY");
    }
}
