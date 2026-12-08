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
    private static final String[] FILES = Stream.concat(Stream.of("Requests", "Ended", "Explored", "Given",
            "home/GetTheRootTest", "owners/GetOwnersTest", "owners/GetOwnersEditTest", "vets/GetVetsTest")
            .map(name -> JAVA + name + ".java"),
            Stream.of("resources/org/example/behaviours/explored.json")).toArray(String[]::new);

    private static Map<String, String> written(final Path folder, final String... behaviours) throws IOException {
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
                () -> assertThat(sources.get(JAVA + "Requests.java")).startsWith("// Written by airgap's local start.")
                        .contains("package org.example.behaviours;\n\nimport io.restassured.RestAssured;"),
                () -> assertThat(sources.get(JAVA + "owners/GetOwnersTest.java")).contains(
                        "package org.example.behaviours.owners;", "import org.example.ShopApplicationForTesting;",
                        "requests = new Requests(ShopApplicationForTesting.running().reset().address());",
                        "@Order(1)\n    @DisplayName(\"GET /owners/1: 200 OK\")\n    void getsOwners() {")
                        .doesNotContain("Disabled", "/owners/2"));
    }

    @Test
    void namesEachTestForItsOutcomeAndKeepsTheFirstOfEach(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, orders("\"name\":\"Ann\"", 200, ""),
                orders("\"name\":\"Lee\"", 200, ""), orders("", 400, "name"),
                orders("\"deliveryDate\":\"x\"", 400, "deliveryDate"), orders("", 404, ""),
                with(behaviour("POST /owners/1/edit", 200), ",\"group\":\"OwnerController\","
                        + "\"operation\":\"processUpdateOwnerForm\""),
                behaviour("GET /owners/{ownerId}", 404), behaviour("DELETE /owners", 405));
        final String orders = sources.get(JAVA + "orders/PlaceAnOrderTest.java");
        assertAll(
                () -> assertThat(orders).contains("void placesTheOrder() {", "void isRejectedWithoutName() {",
                        "void isRejectedForItsDeliveryDate() {", "void isNotFound() {",
                        "assertAll(requests.upTo(0)\n", ".send(\"POST /api/v1/orders\",",
                        "\"application/x-www-form-urlencoded\",", "\"name=Ann\")")
                        .doesNotContain("name=Lee"),
                () -> assertThat(sources.get(JAVA + "owner/ProcessUpdateOwnerFormTest.java"))
                        .contains("void processesUpdateOwnerForm() {"),
                () -> assertThat(sources.get(JAVA + "owners/GetOwnersByOwnerIdTest.java"))
                        .contains("void isNotFound() {", "upTo(6)\n", ".send(\"GET /owners/{ownerId}\")"),
                () -> assertThat(sources.get(JAVA + "owners/DeleteOwnersTest.java")).contains("void isNotAllowed() {"));
    }

    @Test
    void writesAServerErrorDisabledWithWhyAndADateForTheDayItRuns(@TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, behaviour("GET /oups", 500),
                sent("POST /oups", "\"visitDate\":\"{today+1}\"", 200));
        assertAll(
                () -> assertThat(sources.get(JAVA + "oups/GetOupsTest.java")).contains(
                        "import org.junit.jupiter.api.Disabled;",
                        "@Disabled(\"500 on H2 when explored: see local start's H2 compatibility verdicts\")",
                        "void failsWithAServerError() {"),
                () -> assertThat(sources.get(JAVA + "oups/PostOupsTest.java")).contains("\"visitDate={today+1}\""));
    }

    @Test
    void sendsTheRequestTheExplorerKeptWithItsOperationsHeadersAndReadsTheSettingsWhenItRuns(
            @TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, with(orders("", 200, ""), ",\"request\":{\"address\":"
                + "\"/api/v1/orders?shop={given.shop}\",\"content_type\":\"application/json\",\"body\":"
                + "\"{\\\"name\\\":\\\"Ann\\\"}\",\"headers\":{\"Accept\":\"text/csv\"}}"));
        assertAll(
                () -> assertThat(sources.get(JAVA + "orders/PlaceAnOrderTest.java")).contains(".header(\"Accept\","
                        + " \"text/csv\")\n", ".send(\"POST /api/v1/orders?shop={given.shop}\",",
                        "\"application/json\",", "\"{\\\"name\\\":\\\"Ann\\\"}\")"),
                () -> assertThat(sources.get("resources/org/example/behaviours/explored.json")).contains(
                        "\"method\":\"POST\",\"address\":\"/api/v1/orders?shop={given.shop}\""),
                () -> assertThat(sources.get(JAVA + "Given.java")).contains(
                        "private static final String SETTINGS = \"../testing/airgap-local-start.json\";",
                        "\"explore.headers\""));
    }

    @Test
    void cutsAnOperationWithTooManyOutcomesIntoClassesThatEachFitTheLinesAllowedNamedInWords(
            @TempDir final Path folder) throws IOException {
        final String[] many = new String[40];
        Arrays.setAll(many, at -> orders("", 400, "field" + (char) ('a' + at % 26) + (char) ('a' + at / 26)));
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
