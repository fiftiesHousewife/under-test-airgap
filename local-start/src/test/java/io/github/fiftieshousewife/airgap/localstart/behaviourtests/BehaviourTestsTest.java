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

class BehaviourTestsTest {

    private static final String MAIN = "org.example.ShopApplication";

    private static Map<String, String> written(final Path folder, final String... behaviours) throws IOException {
        final Path file = folder.resolve("behaviours.json");
        Files.write(file, ("{\"behaviours\": [" + String.join(",\n", behaviours) + "]}")
                .getBytes(StandardCharsets.UTF_8));
        return BehaviourTests.launching(file.toFile(), MAIN);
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

    @Test
    void writesAClassForEachFirstPartOfThePathInTheApplicationsAirgapPackageAndTheirRequests(
            @TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, behaviour("GET /", 200),
                behaviour("GET /owners/1", 200), behaviour("GET /vets.html", 200));
        assertAll(
                () -> assertThat(sources).containsOnlyKeys("org/example/airgap/Requests.java",
                        "org/example/airgap/HomeBehavioursTest.java", "org/example/airgap/OwnersBehavioursTest.java",
                        "org/example/airgap/VetsBehavioursTest.java"),
                () -> assertThat(sources.get("org/example/airgap/Requests.java"))
                        .startsWith("package org.example.airgap;\n\nimport io.restassured.RestAssured;"),
                () -> assertThat(sources.get("org/example/airgap/OwnersBehavioursTest.java")).contains(
                        "package org.example.airgap;", "import org.example.ShopApplicationForTesting;",
                        "requests = new Requests(ShopApplicationForTesting.running().reset());",
                        "@Order(1)\n    @DisplayName(\"GET /owners/1: 200 OK\")\n    void getsOwners1() {")
                        .doesNotContain("Disabled"));
    }

    @Test
    void namesEachTestAsASentenceWithHowItWentAndTellsTwoAlikeApartByWhatTheySend(@TempDir final Path folder)
            throws IOException {
        final String source = written(folder, sent("POST /owners/new", "\"firstName\":\"Ann\"", 200),
                sent("POST /owners/new", "\"lastName\":\"Lee\"", 200),
                sent("POST /owners/new", "\"lastName\":\"Day\"", 200),
                behaviour("GET /owners/{ownerId}", 404), behaviour("DELETE /owners", 405))
                .get("org/example/airgap/OwnersBehavioursTest.java");
        assertThat(source).contains("void postsOwnersNew() {", "void postsOwnersNewWithLastName() {",
                "void postsOwnersNewWithLastNameDay() {", "void getsOwnersByOwnerIdAndIsNotFound() {",
                "void deletesOwnersAndIsRefusedAsMethodNotAllowed() {",
                "requests.send(\"POST\", \"/owners/new\", Requests.values(\"firstName\", \"Ann\"));",
                "assertAll(() -> assertEquals(404, ended.status()),");
    }

    @Test
    void writesAServerErrorDisabledWithWhyAndADateForTheDayItRuns(@TempDir final Path folder) throws IOException {
        final String source = written(folder, behaviour("GET /oups", 500),
                sent("POST /oups", "\"visitDate\":\"{today+1}\"", 200))
                .get("org/example/airgap/OupsBehavioursTest.java");
        assertThat(source).contains("import org.junit.jupiter.api.Disabled;",
                "@Disabled(\"GET /oups answered 500 Internal Server Error on H2 when the explorer sent it",
                "void getsOupsAndFailsWithAServerError() {", "Requests.values(\"visitDate\", Requests.date(1))");
    }

    @Test
    void writesNothingWithoutBehaviours(@TempDir final Path folder) throws IOException {
        assertThat(BehaviourTests.launching(folder.resolve("none.json").toFile(), MAIN)).isEmpty();
    }
}
