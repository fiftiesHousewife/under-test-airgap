package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.lang.reflect.InvocationTargetException;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

// A replacement that clashes on a unique key, as H2 reports it through reflection, runs again, up to three times; any
// other failure is thrown at once
class KeyClashesTest {

    private static final String CLASH = "23505";

    @Test
    void runsAReplacementAgainAfterAKeyClashAsH2ReportsItThroughReflection() throws Exception {
        final AtomicInteger runs = new AtomicInteger();
        KeyClashes.retried(() -> {
            if (runs.incrementAndGet() == 1) {
                throw new InvocationTargetException(new SQLException("key 1", CLASH));
            }
        });
        assertThat(runs).hasValue(2);
    }

    @Test
    void throwsAnyOtherFailureAtOnceAndAClashAfterThreeTries() {
        final AtomicInteger others = new AtomicInteger();
        final AtomicInteger clashes = new AtomicInteger();
        assertAll(
                () -> assertThatThrownBy(() -> KeyClashes.retried(() -> {
                    others.incrementAndGet();
                    throw new SQLException("syntax", "42000");
                })).isInstanceOf(SQLException.class),
                () -> assertThat(others).hasValue(1),
                () -> assertThatThrownBy(() -> KeyClashes.retried(() -> {
                    clashes.incrementAndGet();
                    throw new SQLException("key 1", CLASH);
                })).isInstanceOf(SQLException.class),
                () -> assertThat(clashes).hasValue(KeyClashes.MOST_TRIES));
    }
}
