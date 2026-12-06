package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// A test class's source: its package, the application started once for the run and its databases reset before the
// class, and a test for each of its behaviours; and the source of Requests, from its template.
final class TestClass {

    private static final String SUB_PACKAGE = "airgap";
    private static final String REQUESTS_TEMPLATE = "Requests.java.template";

    private TestClass() {
    }

    // The application's package with .airgap after it, or none for an application in the default package
    static String packageOf(final String main) {
        final int dot = main.lastIndexOf('.');
        return dot < 0 ? "" : main.substring(0, dot) + "." + SUB_PACKAGE;
    }

    static String of(final String main, final String name, final List<Map<?, ?>> behaviours) {
        final StringBuilder source = new StringBuilder(head(main, name, behaviours));
        final MethodNames names = new MethodNames();
        for (int at = 0; at < behaviours.size(); at++) {
            source.append(TestMethod.of(at + 1, names.of(behaviours.get(at)), behaviours.get(at)));
        }
        return source.append("}\n").toString();
    }

    static String requests(final String main) {
        return requestsTemplate().replace("{{package}}", packageLine(main));
    }

    private static String head(final String main, final String name, final List<Map<?, ?>> behaviours) {
        final String simple = main.substring(main.lastIndexOf('.') + 1);
        return packageLine(main)
                + "import static org.junit.jupiter.api.Assertions.assertAll;\n"
                + "import static org.junit.jupiter.api.Assertions.assertEquals;\n\n"
                + (main.indexOf('.') < 0 ? "" : "import " + main + "ForTesting;\n")
                + "import org.junit.jupiter.api.BeforeAll;\n"
                + (anyFailed(behaviours) ? "import org.junit.jupiter.api.Disabled;\n" : "")
                + "import org.junit.jupiter.api.DisplayName;\n"
                + "import org.junit.jupiter.api.MethodOrderer;\n"
                + "import org.junit.jupiter.api.Order;\n"
                + "import org.junit.jupiter.api.Test;\n"
                + "import org.junit.jupiter.api.TestMethodOrder;\n\n"
                + "// Written by airgap's local start from the explorer's behaviours, in the order it sent them.\n"
                + "@TestMethodOrder(MethodOrderer.OrderAnnotation.class)\nclass " + name + " {\n\n"
                + "    private static Requests requests;\n\n"
                + "    @BeforeAll\n    static void start() {\n"
                + "        requests = new Requests(" + simple + "ForTesting.running().reset());\n    }\n";
    }

    private static boolean anyFailed(final List<Map<?, ?>> behaviours) {
        return behaviours.stream().anyMatch(each -> Statuses.isServerError(Values.number(each, "status", 0)));
    }

    private static String packageLine(final String main) {
        final String javaPackage = packageOf(main);
        return javaPackage.isEmpty() ? "" : "package " + javaPackage + ";\n\n";
    }

    private static String requestsTemplate() {
        try (InputStream in = TestClass.class.getResourceAsStream(REQUESTS_TEMPLATE);
                BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return lines.lines().collect(Collectors.joining("\n", "", "\n"));
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: the Requests template is missing from local start's jar", e);
        }
    }
}
