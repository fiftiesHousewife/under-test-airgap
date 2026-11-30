package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.cucumber.core.gherkin.Pickle;
import io.cucumber.core.runner.Runner;
import io.cucumber.plugin.event.Location;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

// A Cucumber scenario is the test behind the calls made while Cucumber's runner runs it, named by its feature file,
// line and name, with its tags. A thread started during it, as a cluster's or a cache's is, still names it once it
// has ended, and the thread the scenario ran on; and names the tests running at the time of its call.
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class TestContextTest {

    private static final String SCENARIO = "features/orders.feature:12 Placing an order";

    // As Cucumber's own scenario class is: not public, so the agent must read it through the Pickle interface.
    private static final class OrdersScenario implements Pickle {
        @Override
        public URI getUri() {
            return URI.create("classpath:features/orders.feature");
        }

        @Override
        public Location getLocation() {
            return new Location(12);
        }

        @Override
        public String getName() {
            return "Placing an order";
        }

        @Override
        public List<String> getTags() {
            return Arrays.asList("@orders", "@smoke");
        }
    }

    private static void lookUp(final String host) {
        try {
            InetAddress.getByName(host);
        } catch (UnknownHostException refused) {
            // Refused, as expected: only the report line matters.
        }
    }

    @Test
    void namesTheScenarioByItsFeatureFileLineAndTags() throws IOException {
        new Runner(() -> lookUp("cucumber-scenario.example.invalid")).runPickle(new OrdersScenario());

        assertThat(ReportLines.about("cucumber-scenario.example.invalid")).singleElement().asString().contains(
                "\"test\":\"" + SCENARIO + "\"", "\"test_tags\":[\"@orders\",\"@smoke\"]",
                "\"test_thread\":\"" + Thread.currentThread().getName() + "\"");
    }

    @Test
    void aThreadStartedDuringTheScenarioNamesItAfterItEnds() throws InterruptedException, IOException {
        final CountDownLatch scenarioOver = new CountDownLatch(1);
        final AtomicReference<Thread> cacheThread = new AtomicReference<>();
        new Runner(() -> {
            final Thread thread = new Thread(() -> {
                awaitQuietly(scenarioOver);
                lookUp("cache-thread.example.invalid");
            }, "cache-thread");
            thread.start();
            cacheThread.set(thread);
        }).runPickle(new OrdersScenario());
        scenarioOver.countDown();
        cacheThread.get().join();

        final String line = ReportLines.about("cache-thread.example.invalid").get(0);
        assertAll(
                () -> assertThat(line).as("no test of its own").doesNotContain(",\"test\":"),
                () -> assertThat(line).contains("\"thread\":\"cache-thread\"",
                        "\"thread_started_during\":{\"test\":\"" + SCENARIO + "\",\"thread\":\""
                                + Thread.currentThread().getName() + "\"}"));
    }

    private static void awaitQuietly(final CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }
}
