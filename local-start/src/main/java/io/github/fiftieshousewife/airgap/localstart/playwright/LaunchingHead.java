package io.github.fiftieshousewife.airgap.localstart.playwright;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.net.URI;

// The head of the test class when it launches the application itself, through <Application>ForTesting, before its
// tests and closes it after them, on the port Spring chose. Set airgap.base to test one started already.
final class LaunchingHead {

    private static final String FIELDS = "    private static ConfigurableApplicationContext application;\n"
            + "    private static Playwright playwright;\n    private static APIRequestContext request;\n\n";
    private static final String CLOSE = "    @AfterAll\n    static void close() {\n        request.dispose();\n"
            + "        playwright.close();\n        if (application != null) {\n            application.close();\n"
            + "        }\n    }\n\n" + TestSource.HELPERS;

    private LaunchingHead() {
    }

    static String of(final String base, final String main) {
        final int dot = main.lastIndexOf('.');
        final String path = URI.create(base).getRawPath();
        return (dot < 0 ? "" : "package " + main.substring(0, dot) + ";\n\n")
                + "import org.springframework.context.ConfigurableApplicationContext;\n"
                + TestSource.IMPORTS
                + TestSource.CLASS_LINE
                + FIELDS
                + "    @BeforeAll\n    static void open() {\n"
                + "        String base = System.getProperty(\"airgap.base\");\n"
                + "        if (base == null) {\n"
                + "            application = " + main.substring(dot + 1) + "ForTesting.start();\n"
                + "            base = \"http://localhost:\" + application.getEnvironment().getProperty("
                + "\"local.server.port\") + " + JsonWriting.quoted(path == null ? "" : path) + ";\n"
                + "        }\n"
                + "        playwright = Playwright.create();\n"
                + "        request = playwright.request().newContext(new APIRequest.NewContextOptions()"
                + ".setBaseURL(base));\n    }\n\n"
                + CLOSE;
    }
}
