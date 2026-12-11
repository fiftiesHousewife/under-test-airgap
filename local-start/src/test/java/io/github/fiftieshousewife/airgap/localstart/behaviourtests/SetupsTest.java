package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A test class sends the sign-in, a request that sent a settings value and set a cookie, before its tests, and a test
// loads the data its request met, as the explorer met it, before sending it; the setup's fixture holds only the
// sign-in, and each table's state at the explorer's start, which the first class's setup checks the tables against.
class SetupsTest {

    private static final String JAVA = "java/org/example/behaviours/";

    // A behaviour's JSON: its method, address, status and the request it sent
    private static String sent(final String request, final int status, final String requestSent) {
        final String[] methodAndAddress = request.split(" ");
        return "{\"method\":\"" + methodAndAddress[0] + "\",\"address\":\"" + methodAndAddress[1]
                + "\",\"values\":{},\"given\":[],\"status\":" + status + ",\"ended_at\":\"" + methodAndAddress[1]
                + "\",\"statements\":[],\"request\":{" + requestSent + "}}";
    }

    // Versions of a table's rows, as the explorer's run wrote them out, in a file named for the first
    private static void written(final Path folder, final String file, final String rows) throws IOException {
        final int slash = file.indexOf('/');
        final Path versions = Files.createDirectories(folder.resolve("calls-data/shop/" + file.substring(0, slash)))
                .resolve(file.substring(slash + 1));
        Files.write(versions, ("\"AIRGAP_ROW\",\"id\"\n" + rows).getBytes(StandardCharsets.UTF_8));
    }

    // The orders' versions 2 and 3, then 10
    private static void writtenInTwoFiles(final Path folder) throws IOException {
        written(folder, "orders/10.csv", "\"10\",\"9\"\n");
        written(folder, "orders/2.csv", "\"2\",\"7\"\n\"3\",\"8\"\n");
    }

    // The same, with the data it met
    private static String meeting(final String behaviour, final String data) {
        return behaviour.substring(0, behaviour.length() - 1) + ",\"data\":[\"shop/orders@2-3\", \"" + data + "\"]}";
    }

    private static String settingACookie(final String behaviour) {
        return behaviour.substring(0, behaviour.length() - 1) + ",\"sets_cookie\":true}";
    }

    private static Map<String, String> signedInAndOrdering(final Path folder) throws IOException {
        writtenInTwoFiles(folder);
        return BehaviourTestsTest.written(folder,
                settingACookie(sent("POST /login", 302, "\"address\":\"/login\",\"content_type\":"
                        + "\"application/x-www-form-urlencoded\",\"body\":\"password={given.password}\"")),
                sent("POST /api/v1/orders", 201, "\"address\":\"/api/v1/orders\",\"content_type\":"
                        + "\"application/json\",\"body\":\"{}\""),
                meeting(sent("GET /api/v1/orders/7", 200, "\"address\":\"/api/v1/orders/7\""), "shop/clients@"));
    }

    @Test
    void signsInBeforeTheClassAndKeepsTheDataEachTestMetBesideIt(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = signedInAndOrdering(folder);
        assertAll(
                () -> assertThat(sources.get(JAVA + "orders/GetOrdersTest.java")).contains(
                        "import static org.example.behaviours.SetupRequests.SIGN_IN;",
                        "class GetOrdersTest extends CharacterizationTest {",
                        "@BeforeAll\n    static void setUp() {\n        sendFirst(SIGN_IN);\n"),
                () -> assertThat(sources.get(JAVA + "SetupRequests.java"))
                        .contains("public static final int SIGN_IN = 0;"),
                () -> assertThat(sources.get("resources/org/example/behaviours/orders/GetOrdersTest.json"))
                        .isEqualTo("{\"gettingOrdersSucceeds\":[\"shop/orders@2-3\",\"shop/clients@\"]}\n"),
                () -> assertThat(sources.get("resources/org/example/behaviours/setup.json"))
                        .contains("\"at\":0,").doesNotContain("\"at\":1,"),
                () -> assertThat(sources.get("resources/airgap/data/shop/orders.csv"))
                        .isEqualTo("\"AIRGAP_ROW\",\"id\"\n\"2\",\"7\"\n\"3\",\"8\"\n\"10\",\"9\"\n"),
                () -> assertThat(sources).doesNotContainKey("resources/airgap/data/shop/clients.csv"));
    }

    @Test
    void checksEachTableAgainstTheExplorersStartBeforeTheFirstClass(@TempDir final Path folder) throws IOException {
        written(folder, "orders/1.csv", "\"1\",\"5\"\n");
        Files.write(folder.resolve("calls-data-start.jsonl"), ("{\"table\":\"orders\",\"data\":\"shop/orders@1\"}\n"
                + "{\"table\":\"clients\",\"data\":\"shop/clients@\"}\n").getBytes(StandardCharsets.UTF_8));
        final Map<String, String> sources = BehaviourTestsTest.written(folder,
                sent("GET /api/v1/orders", 200, "\"address\":\"/api/v1/orders\""));
        assertAll(
                () -> assertThat(sources.get(JAVA + "StartingDataTest.java")).contains(
                        "name = \"{0} starts as the explorer met it\"",
                        "void startsAsTheExplorerMetIt(final String table) {\n"
                                + "        assertEquals(\"\", Setup.startedAs(table));"),
                () -> assertThat(sources.get(JAVA + "Setup.java")).contains(
                        "ShopApplicationForTesting.running().differing(started)",
                        "return START.stream().map(each -> each.substring(0, each.indexOf('@')))"),
                () -> assertThat(sources.get("resources/org/example/behaviours/setup.json"))
                        .endsWith("\"start\": [\"shop/orders@1\",\"shop/clients@\"]}\n"),
                () -> assertThat(sources.get("resources/airgap/data/shop/orders.csv"))
                        .isEqualTo("\"AIRGAP_ROW\",\"id\"\n\"1\",\"5\"\n"));
    }

    @Test
    void sendsNothingFirstWhenNoRequestThatSentASettingsValueSetACookie(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = BehaviourTestsTest.written(folder,
                sent("POST /api/v1/clients", 200, "\"address\":\"/api/v1/clients\",\"content_type\":"
                        + "\"application/json\",\"body\":\"{\\\"officeId\\\":{given.officeId}}\""),
                sent("GET /api/v1/orders", 200, "\"address\":\"/api/v1/orders\""));
        assertThat(sources.get(JAVA + "orders/GetOrdersTest.java")).doesNotContain("sendFirst");
    }
}
