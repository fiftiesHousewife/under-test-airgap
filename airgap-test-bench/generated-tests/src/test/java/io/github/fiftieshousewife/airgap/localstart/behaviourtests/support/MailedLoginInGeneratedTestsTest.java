package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.BehaviourTests;
import io.github.fiftieshousewife.airgap.standins.mail.KeptMail;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.tools.ToolProvider;
import org.example.mailedlogin.SampleApplicationForTesting;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.junit.platform.launcher.listeners.TestExecutionSummary;

// The tests generated for an application logged in to by a mailed code, compiled and run against it: each logs in
// before it keeps the rows of the tables its request writes, so the login's token row isn't counted as its own; the
// test of the request that sends the code back sends a new one, and the test of the request that ends a token sends
// the one its own login got, as the explorer's were spent or ended with its run
@Tag("no-sandbox")
@SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "UNENCRYPTED_SERVER_SOCKET"},
        justification = "Compiling and loading the generated sources throws what the compiler and reflection throw;"
        + " a socket opened and closed at once, for a free port")
class MailedLoginInGeneratedTestsTest {

    private static final String MAIN = "org.example.mailedlogin.SampleApplication";
    private static final List<String> KEPT = List.of("behaviours.json", "explore-login.json",
            "calls-data/auth/tokens/1.csv", "calls-made-columns.jsonl", "explore-settings.json");

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static void copied(final Path kept) throws IOException {
        for (final String name : KEPT) {
            final Path file = kept.resolve(name);
            Files.createDirectories(Objects.requireNonNull(file.getParent()));
            try (InputStream in = Objects.requireNonNull(MailedLoginInGeneratedTestsTest.class
                    .getResourceAsStream("mailedlogin/" + name))) {
                Files.copy(in, file);
            }
        }
    }

    // Each generated source under sources, each fixture under classes, and the compiler's arguments for the sources
    private static List<String> written(final Map<String, String> generated, final Path folder) throws IOException {
        final List<String> arguments = new ArrayList<>(List.of("-proc:none", "-cp",
                System.getProperty("java.class.path"), "-d", folder.resolve("classes").toString()));
        for (final Map.Entry<String, String> each : generated.entrySet()) {
            final Path file = placed(folder, each.getKey());
            final boolean source = each.getKey().startsWith(BehaviourTests.JAVA);
            Files.createDirectories(Objects.requireNonNull(file.getParent()));
            Files.writeString(file, each.getValue());
            arguments.addAll(source ? List.of(file.toString()) : List.of());
        }
        return arguments;
    }

    // A generated source under sources, a fixture under classes, each at its path in its source set
    private static Path placed(final Path folder, final String generated) {
        return generated.startsWith(BehaviourTests.JAVA)
                ? folder.resolve("sources").resolve(generated.substring(BehaviourTests.JAVA.length()))
                : folder.resolve("classes").resolve(generated.substring(BehaviourTests.RESOURCES.length()));
    }

    // The generated test classes, compiled into classes, their fixtures beside them
    private static List<Class<?>> compiled(final Map<String, String> generated, final Path folder) throws Exception {
        final Path classes = folder.resolve("classes");
        final List<String> arguments = written(generated, folder);
        final ByteArrayOutputStream errors = new ByteArrayOutputStream();
        final int compiled = ToolProvider.getSystemJavaCompiler().run(null, null, errors,
                arguments.toArray(new String[0]));
        assertThat(compiled).as(errors.toString(StandardCharsets.UTF_8)).isZero();
        final URLClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL()},
                MailedLoginInGeneratedTestsTest.class.getClassLoader());
        final List<Class<?>> tests = new ArrayList<>();
        for (final String path : generated.keySet().stream().filter(key -> key.endsWith("Test.java"))
                .collect(Collectors.toList())) {
            tests.add(loader.loadClass(path.substring(BehaviourTests.JAVA.length(), path.length() - ".java".length())
                    .replace('/', '.')));
        }
        return tests;
    }

    private static TestExecutionSummary ran(final List<Class<?>> tests) {
        final SummaryGeneratingListener summary = new SummaryGeneratingListener();
        LauncherFactory.create().execute(LauncherDiscoveryRequestBuilder.request().selectors(tests.stream()
                .map(DiscoverySelectors::selectClass).collect(Collectors.toList())).build(), summary);
        return summary.getSummary();
    }

    @Test
    void logsInBeforeKeepingTheRowsAndSendsTheLoginsOwnCodeAndToken(@TempDir final Path folder) throws Exception {
        final Path kept = folder.resolve("kept");
        copied(kept);
        final List<Class<?>> tests = compiled(BehaviourTests.launching(kept.resolve("behaviours.json").toFile(), MAIN,
                kept.resolve("explore-settings.json").toString()), folder);
        final int mailPort = freePort();
        System.setProperty("airgap.localStartSettings", kept.resolve("explore-settings.json").toString());
        try (KeptMail mail = KeptMail.on(mailPort);
             CodeMailingApplication application = new CodeMailingApplication(mailPort)) {
            SampleApplicationForTesting.serve(application.address(), application::tokenRows);
            final TestExecutionSummary summary = ran(tests);
            assertAll(
                    () -> assertThat(summary.getFailures().stream().map(failure -> failure.getTestIdentifier()
                            .getDisplayName() + ": " + failure.getException()).collect(Collectors.toList())).isEmpty(),
                    () -> assertThat(summary.getTestsSucceededCount()).isEqualTo(3),
                    () -> assertThat(mail.count()).isPositive());
        } finally {
            System.clearProperty("airgap.localStartSettings");
        }
    }
}
