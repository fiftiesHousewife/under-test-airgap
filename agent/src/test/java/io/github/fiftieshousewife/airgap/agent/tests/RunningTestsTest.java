package io.github.fiftieshousewife.airgap.agent.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.CallContext;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

// A test's scope carries its tags, its class's too, and the thread it started on; a thread with no test of its own
// names the tests running elsewhere, innermost only, and the test it was started during once that has ended.
class RunningTestsTest {

    @AfterEach
    void leaveEverything() {
        while (RunningTests.current() != null) {
            RunningTests.leave();
        }
    }

    @Test
    void aTestHasItsClassesTagsAndTheThreadItStartedOn() {
        RunningTests.enter("OrdersTest", Arrays.asList("database"));
        RunningTests.enter("OrdersTest.places", Arrays.asList("slow", "database"));
        final CallContext context = RunningTests.context();

        assertAll(
                () -> assertThat(context.getTest()).isEqualTo("OrdersTest.places"),
                () -> assertThat(context.getTags()).containsExactly("database", "slow"),
                () -> assertThat(context.getTestThread()).isEqualTo(Thread.currentThread().getName()));
    }

    @Test
    void aScenarioKeepsItsNameWhenATestRunnerAnnouncesATestInsideIt() {
        RunningTests.enterScenario("orders.feature:12 Placing an order", Arrays.asList("orders"));
        RunningTests.enter("Placing an order(Orders)", Arrays.asList("junit"));
        final CallContext inside = RunningTests.context();
        RunningTests.leave();
        final String afterTheRunnersTest = RunningTests.current();

        assertAll(
                () -> assertThat(inside.getTest()).isEqualTo("orders.feature:12 Placing an order"),
                () -> assertThat(inside.getTags()).containsExactly("junit", "orders"),
                () -> assertThat(afterTheRunnersTest).isEqualTo("orders.feature:12 Placing an order"));
    }

    @Test
    void aThreadWithNoTestNamesTheInnermostTestsRunning() throws ExecutionException, InterruptedException {
        final ExecutorService earlier = Executors.newSingleThreadExecutor();
        earlier.submit(() -> { }).get();
        RunningTests.enter("OrdersTest");
        RunningTests.enter("OrdersTest.places");
        final CallContext elsewhere = earlier.submit(RunningTests::context).get();
        earlier.shutdown();

        assertAll(
                () -> assertThat(elsewhere.getTest()).isNull(),
                () -> assertThat(elsewhere.getStartedDuringTest()).as("started before any test").isNull(),
                () -> assertThat(elsewhere.getTestsRunning()).containsExactly("OrdersTest.places"));
    }

    // Starts a thread during the test, which waits for the go-ahead, then gives its context.
    private static Future<CallContext> poolThreadStartedNow(final CountDownLatch goAhead) {
        final FutureTask<CallContext> context = new FutureTask<>(() -> {
            goAhead.await();
            return RunningTests.context();
        });
        new Thread(context, "pool").start();
        return context;
    }

    @Test
    void aThreadStartedDuringATestNamesItAfterItEnds() throws ExecutionException, InterruptedException {
        final CountDownLatch goAhead = new CountDownLatch(1);
        RunningTests.enter("OrdersTest.places");
        final Future<CallContext> started = poolThreadStartedNow(goAhead);
        RunningTests.leave();
        RunningTests.enter("PaymentsTest.pays");
        goAhead.countDown();
        final CallContext seen = started.get();

        assertAll(
                () -> assertThat(seen.getTest()).isNull(),
                () -> assertThat(seen.getStartedDuringTest()).isEqualTo("OrdersTest.places"),
                () -> assertThat(seen.getStartedDuringThread()).isEqualTo(Thread.currentThread().getName()),
                () -> assertThat(seen.getTestsRunning()).containsExactly("PaymentsTest.pays"));
    }
}
