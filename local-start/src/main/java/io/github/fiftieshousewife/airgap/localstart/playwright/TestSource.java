package io.github.fiftieshousewife.airgap.localstart.playwright;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// The Java text of the test class: its head, with the request context made once for all its tests, and one test for
// each behaviour, named for its order, method and path.
final class TestSource {

    static final String IMPORTS = "import com.microsoft.playwright.APIRequest;\n"
            + "import com.microsoft.playwright.APIRequestContext;\n"
            + "import com.microsoft.playwright.APIResponse;\n"
            + "import com.microsoft.playwright.Playwright;\n"
            + "import com.microsoft.playwright.options.FormData;\n"
            + "import com.microsoft.playwright.options.RequestOptions;\n"
            + "import java.net.URI;\n"
            + "import java.time.LocalDate;\n"
            + "import org.junit.jupiter.api.AfterAll;\n"
            + "import org.junit.jupiter.api.BeforeAll;\n"
            + "import org.junit.jupiter.api.MethodOrderer;\n"
            + "import org.junit.jupiter.api.Order;\n"
            + "import org.junit.jupiter.api.Test;\n"
            + "import org.junit.jupiter.api.TestMethodOrder;\n\n"
            + "import static org.junit.jupiter.api.Assertions.assertEquals;\n\n";
    static final String CLASS_LINE = "// Written by airgap's local start from the explorer's behaviours: each request"
            + " in the order sent.\n@TestMethodOrder(MethodOrderer.OrderAnnotation.class)\nclass "
            + PlaywrightTests.CLASS + " {\n\n";
    static final String HELPERS = "    private static String value(final String field) {\n"
            + "        return System.getProperty(\"airgap.value.\" + field, \"\");\n    }\n\n"
            + "    private static String date(final int days) {\n"
            + "        return LocalDate.now().plusDays(days).toString();\n    }\n\n"
            + "    private static String endedAt(final APIResponse response) {\n"
            + "        final URI ended = URI.create(response.url());\n"
            + "        final String query = ended.getRawQuery();\n"
            + "        final String path = ended.getRawPath().replaceFirst(\"(?i);jsessionid=[^/]*\", \"\");\n"
            + "        return path + (query == null ? \"\" : \"?\" + query);\n"
            + "    }\n";

    private static final Pattern NOT_IN_A_NAME = Pattern.compile("[^A-Za-z0-9]++");

    private TestSource() {
    }

    static String head(final String base) {
        return IMPORTS
                + CLASS_LINE
                + "    private static final String BASE = System.getProperty(\"airgap.base\", "
                + JsonWriting.quoted(base) + ");\n"
                + "    private static Playwright playwright;\n"
                + "    private static APIRequestContext request;\n\n"
                + "    @BeforeAll\n    static void open() {\n        playwright = Playwright.create();\n"
                + "        request = playwright.request().newContext(new APIRequest.NewContextOptions()"
                + ".setBaseURL(BASE));\n    }\n\n"
                + "    @AfterAll\n    static void close() {\n        request.dispose();\n        playwright.close();\n"
                + "    }\n\n"
                + HELPERS;
    }

    static String test(final int order, final Map<?, ?> behaviour) {
        final String method = Values.text(behaviour, "method", "GET");
        final String address = Values.text(behaviour, "address", "/");
        return "\n    @Test\n    @Order(" + order + ")\n    void " + nameOf(order, method, address) + "() {\n"
                + "        final APIResponse response = request.fetch(" + JsonWriting.quoted(address)
                + ", RequestOptions.create().setMethod(" + JsonWriting.quoted(method) + ")"
                + Fields.of(method, behaviour) + ");\n"
                + "        assertEquals(" + Values.number(behaviour, "status", 0) + ", response.status());\n"
                + "        assertEquals(" + JsonWriting.quoted(Values.text(behaviour, "ended_at", address))
                + ", endedAt(response));\n    }\n";
    }

    private static String nameOf(final int order, final String method, final String address) {
        final String words = NOT_IN_A_NAME.matcher(address).replaceAll("_");
        return String.format(Locale.ROOT, "behaviour%03d_%s%s", order, method.toLowerCase(Locale.ROOT),
                words.length() > 60 ? words.substring(0, 60) : words);
    }
}
