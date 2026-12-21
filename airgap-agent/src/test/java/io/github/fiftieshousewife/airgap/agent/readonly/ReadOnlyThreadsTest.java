package io.github.fiftieshousewife.airgap.agent.readonly;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReadOnlyThreadsTest {

    private static final String INSERT = "INSERT INTO loan VALUES (1)";

    @Test
    @DisplayName("A thread that may only read is blocked from a write and not from a query, until its mark ends")
    void blocksAWriteOnlyWhileTheThreadIsMarked() {
        ReadOnlyThreads.started();
        final Throwable blocked;
        try {
            blocked = catching(INSERT);
            ReadOnlyThreads.check("SELECT 1");
        } finally {
            ReadOnlyThreads.ended();
        }
        assertAll(
                () -> assertThatThrownBy(() -> {
                    throw blocked;
                }).isInstanceOf(ReadOnlyThreads.Blocked.class).hasMessageContaining("(INSERT)")
                        .hasMessageNotContaining("loan"),
                () -> assertThatCode(() -> ReadOnlyThreads.check(INSERT)).doesNotThrowAnyException());
    }

    @Test
    @DisplayName("A mark inside another ends with it, and the outer one still blocks")
    void keepsTheOuterMark() {
        ReadOnlyThreads.started();
        ReadOnlyThreads.started();
        ReadOnlyThreads.ended();
        try {
            assertThatThrownBy(() -> ReadOnlyThreads.check(INSERT)).isInstanceOf(ReadOnlyThreads.Blocked.class);
        } finally {
            ReadOnlyThreads.ended();
        }
    }

    @Test
    @DisplayName("Another thread's writes go through while one thread may only read")
    void leavesOtherThreadsAlone() throws InterruptedException {
        final AtomicReference<Throwable> other = new AtomicReference<>();
        ReadOnlyThreads.started();
        try {
            final Thread thread = new Thread(() -> other.set(catching(INSERT)));
            thread.start();
            thread.join();
        } finally {
            ReadOnlyThreads.ended();
        }
        assertThatCode(() -> {
            if (other.get() != null) {
                throw other.get();
            }
        }).doesNotThrowAnyException();
    }

    private static Throwable catching(final String sql) {
        try {
            ReadOnlyThreads.check(sql);
            return null;
        } catch (ReadOnlyThreads.Blocked e) {
            return e;
        }
    }
}
