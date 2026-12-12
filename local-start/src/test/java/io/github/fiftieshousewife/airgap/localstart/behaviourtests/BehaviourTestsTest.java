package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The behaviours' tests go in the application's behaviours package: a class for each operation, named from the API
// document's summary or the handler's method, else the method and path; a package for its group; a test for each
// outcome, named for it, the first behaviour that had it
class BehaviourTestsTest {

    private static final String MAIN = "org.example.ShopApplication";
    private static final String SETTINGS = "../testing/airgap-local-start.json";
    private static final String JAVA = "java/org/example/behaviours/";
    private static final String[] FILES = Stream.concat(Stream.of("CharacterizationTest", "Setup",
            "WrittenRow", "ExpectedRow", "Redirects", "CsrfToken", "Given", "home/GetTheRootTest",
            "owners/GetOwnersTest", "owners/GetOwnersEditTest", "vets/GetVetsTest")
            .map(name -> JAVA + name + ".java"),
            Stream.of("resources/org/example/behaviours/setup.json")).toArray(String[]::new);

    static Map<String, String> written(final Path folder, final String... behaviours) throws IOException {
        final Path file = folder.resolve("behaviours.json");
        Files.write(file, ("{\"behaviours\": [" + String.join(",\n", behaviours) + "]}")
                .getBytes(StandardCharsets.UTF_8));
        return BehaviourTests.launching(file.toFile(), MAIN, SETTINGS);
    }

    // "GET /owners" with its status, and no values
    private static String behaviour(final String request, final int status) {
        return sent(request, "", status);
    }

    private static String sent(final String request, final String values, final int status) {
        final String[] methodAndAddress = request.split(" ");
        return "{\"method\":\"" + methodAndAddress[0] + "\",\"address\":\"" + methodAndAddress[1]
                + "\",\"values\":{" + values + "},\"given\":[],\"status\":" + status + ",\"ended_at\":\""
                + methodAndAddress[1] + "\",\"statements\":[]}";
    }

    // The behaviour with more fields, such as its group, operation and reason
    private static String with(final String behaviour, final String more) {
        return behaviour.substring(0, behaviour.length() - 1) + more + "}";
    }

    private static String orders(final String values, final int status, final String reason) {
        return with(sent("POST /api/v1/orders", values, status), ",\"group\":\"Orders\","
                + "\"operation\":\"Place an Order\",\"reason\":\"" + reason + "\"");
    }

    @Test
    void writesAClassForEachRequestInTheApplicationsBehavioursPackageAndTheirRequests(@TempDir final Path folder)
            throws IOException {
        final Map<String, String> sources = written(folder, behaviour("GET /", 200),
                behaviour("GET /owners/1", 200), behaviour("GET /owners/2", 200), behaviour("GET /owners/1/edit", 200),
                behaviour("GET /vets.html", 200));
        assertAll(
                () -> assertThat(sources).containsOnlyKeys(FILES),
                () -> assertThat(sources.get(JAVA + "CharacterizationTest.java"))
                        .startsWith("// Written by airgap's local start.")
                        .contains("@ResourceLock(\"airgap-application\")\npublic abstract class CharacterizationTest"),
                () -> assertThat(sources.get(JAVA + "owners/GetOwnersTest.java")).contains(
                        "package org.example.behaviours.owners;\n\nimport static io.restassured.RestAssured.given;",
                        "@DisplayName(\"Get owners\")\nclass GetOwnersTest extends CharacterizationTest {",
                        "@Test\n    @DisplayName(\"getting owners succeeds\")\n    void gettingOwnersSucceeds() {\n"
                                + "        given()\n            .spec(application())\n        .when()\n"
                                + "            .get(\"/owners/1\")\n        .then()\n            .statusCode(200);")
                        .doesNotContain("Disabled", "/owners/2", "@Order", "BeforeAll", "assertAll"));
    }

    @Test
    void keepsATestForEachDistinctSuccessAndNoneForAFailure(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, orders("\"name\":\"Ann\"", 200, ""),
                orders("\"name\":\"Lee\"", 200, ""), with(orders("\"name\":\"Kim\"", 201, ""),
                ",\"writes\":[\"orders\"],\"statements\":[\"insert into orders(name) values(?)\"]"),
                orders("", 400, "name"), orders("", 404, ""),
                with(behaviour("POST /owners/1/edit", 200), ",\"group\":\"OwnerController\","
                        + "\"operation\":\"processUpdateOwnerForm\""),
                behaviour("GET /owners/{ownerId}", 404), behaviour("DELETE /owners", 405));
        final String orders = sources.get(JAVA + "orders/PlaceAnOrderTest.java");
        assertAll(
                () -> assertThat(orders).contains("void placingAnOrderWritesNoRow() {",
                        "@DisplayName(\"placing an order with name \\\"Kim\\\" adds a row to the orders table\")",
                        ".contentType(\"application/x-www-form-urlencoded\")\n            .body(\"name=Ann\")",
                        ".post(\"/api/v1/orders\")")
                        .doesNotContain("name=Lee", "Rejected", "NotFound", "statusCode(400)", "statusCode(404)"),
                () -> assertThat(sources.get(JAVA + "owner/ProcessUpdateOwnerFormTest.java"))
                        .contains("void processingUpdateOwnerFormWritesNoRow() {"),
                () -> assertThat(sources).doesNotContainKeys(JAVA + "owners/GetOwnersByOwnerIdTest.java",
                        JAVA + "owners/DeleteOwnersTest.java"));
    }

    @Test
    void writesNoTestForAServerErrorAndADateForTheDayItRuns(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, behaviour("GET /oups", 500),
                sent("POST /oups", "\"visitDate\":\"{today+1}\"", 200));
        assertAll(
                () -> assertThat(sources).doesNotContainKey(JAVA + "oups/GetOupsTest.java"),
                () -> assertThat(sources.get(JAVA + "oups/PostOupsTest.java"))
                        .contains(".body(\"visitDate=\" + encoded(today(1)))"));
    }

    @Test
    void sendsTheRequestTheExplorerKeptWithItsOperationsHeadersAndReadsTheSettingsWhenItRuns(
            @TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, with(orders("", 200, ""), ",\"request\":{\"address\":"
                + "\"/api/v1/orders?shop={given.shop}\",\"content_type\":\"application/json\",\"body\":"
                + "\"{\\\"name\\\":\\\"Ann\\\"}\",\"headers\":{\"Accept\":\"text/csv\"}}"));
        assertAll(
                () -> assertThat(sources.get(JAVA + "orders/PlaceAnOrderTest.java")).contains(
                        "import static org.example.behaviours.Json.field;",
                        ".header(\"Accept\", \"text/csv\")\n",
                        ".post(\"/api/v1/orders?shop={shop}\", encoded(givenValue(\"shop\")))",
                        ".body(json(\n                    field(\"name\", \"Ann\")))"),
                () -> assertThat(sources.get(JAVA + "Given.java")).contains(
                        "private static final String SETTINGS = \"../testing/airgap-local-start.json\";",
                        "\"explore.headers\""));
    }

    @Test
    void cutsAnOperationWithTooManyOutcomesIntoClassesThatEachFitTheLinesAllowedNamedInWords(
            @TempDir final Path folder) throws IOException {
        final String[] many = new String[40];
        Arrays.setAll(many, at -> with(orders("", 200, ""), ",\"writes\":[\"table" + (char) ('a' + at % 26)
                + (char) ('a' + at / 26) + "\"]"));
        final Map<String, String> sources = written(folder, many);
        assertAll(
                () -> assertThat(sources).containsKeys(JAVA + "orders/PlaceAnOrderTest.java",
                        JAVA + "orders/PlaceAnOrderContinuedTest.java"),
                () -> assertThat(sources.values()).allMatch(source -> source.split("\n").length <= 150),
                () -> assertThat(sources.keySet()).noneMatch(name -> name.chars().anyMatch(Character::isDigit)));
    }

    @Test
    void writesNothingWithoutBehaviours(@TempDir final Path folder) throws IOException {
        assertThat(BehaviourTests.launching(folder.resolve("none.json").toFile(), MAIN, SETTINGS)).isEmpty();
    }
}
