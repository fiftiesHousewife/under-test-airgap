package io.github.fiftieshousewife.airgap.junit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Gate;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.engine.support.descriptor.AbstractTestDescriptor;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.engine.support.descriptor.ClasspathResourceSource;
import org.junit.platform.engine.support.descriptor.FilePosition;
import org.junit.platform.launcher.TestIdentifier;

// With the agent attached, the listener names the running test, and the report records it with each call.
@Tag("listener")
class AirgapListenerTest {

    @Test
    void namesTheRunningTest() {
        assertThat(Gate.currentTest()).isEqualTo(AirgapListenerTest.class.getName() + ".namesTheRunningTest");
    }

    @Test
    void theReportNamesTheTestBehindARefusedCall() {
        final String host = "listener-test.example.invalid";

        assertAll(
                () -> assertThatThrownBy(() -> InetAddress.getByName(host)).isInstanceOf(UnknownHostException.class),
                () -> assertThat(reportLinesAbout(host)).singleElement().asString().contains("\"test\":\""
                        + AirgapListenerTest.class.getName() + ".theReportNamesTheTestBehindARefusedCall\""));
    }

    private static List<String> reportLinesAbout(final String host) throws IOException {
        return Files.readAllLines(Path.of(System.getProperty("airgap.test.report"))).stream()
                .filter(line -> line.contains(host)).toList();
    }

    @Test
    @Tag("fast")
    void theReportCarriesEveryTagTheTestHasItsClassesIncluded() {
        final String host = "tagged-test.example.invalid";

        assertAll(
                () -> assertThatThrownBy(() -> InetAddress.getByName(host)).isInstanceOf(UnknownHostException.class),
                () -> assertThat(reportLinesAbout(host)).singleElement().asString()
                        .contains("\"test_tags\":[\"fast\",\"listener\"]"));
    }

    @Test
    void namesATestFromAFileByTheFileItsLineAndItsName() {
        final TestDescriptor scenario = new AbstractTestDescriptor(UniqueId.root("feature", "orders"),
                "Placing an order", ClasspathResourceSource.from("features/orders.feature", FilePosition.from(12))) {
            @Override
            public Type getType() {
                return Type.TEST;
            }
        };
        assertThat(AirgapListener.name(TestIdentifier.from(scenario)))
                .isEqualTo("features/orders.feature:12 Placing an order");
    }

    @Test
    void anEnginesOwnRootIsntATestClassThoughItsSourceIsAClass() {
        final TestDescriptor engine = new AbstractTestDescriptor(UniqueId.forEngine("cucumber"), "Cucumber",
                ClassSource.from(AirgapListenerTest.class)) {
            @Override
            public Type getType() {
                return Type.CONTAINER;
            }
        };
        final TestDescriptor testClass = new AbstractTestDescriptor(UniqueId.forEngine("junit-jupiter")
                .append("class", "OrdersTest"), "OrdersTest", ClassSource.from(AirgapListenerTest.class)) {
            @Override
            public Type getType() {
                return Type.CONTAINER;
            }
        };

        assertAll(
                () -> assertThat(AirgapListener.isTestClass(TestIdentifier.from(engine))).isFalse(),
                () -> assertThat(AirgapListener.isTestClass(TestIdentifier.from(testClass))).isTrue());
    }

    @Test
    void doesNothingWithoutTheAgent() {
        final GateBridge none = GateBridge.load("io.github.example.NoSuchGate");
        none.enterTest("ignored");
        none.allow("ignored.example.invalid");
        none.leaveTest();

        assertAll(
                () -> assertThat(none.isAttached()).isFalse(),
                () -> assertThat(GateBridge.agent().isAttached()).isTrue());
    }
}
