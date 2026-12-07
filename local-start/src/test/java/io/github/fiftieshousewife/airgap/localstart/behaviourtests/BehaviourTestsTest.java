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

class BehaviourTestsTest {

    private static final String MAIN = "org.example.ShopApplication";
    private static final String[] FILES = Stream.concat(Stream.of("Requests", "Explored", "Form",
            "home/HomeBehavioursTest", "owners/OwnersBehavioursTest", "owners/OwnersEditBehavioursTest",
            "vets/VetsBehavioursTest")
            .map(name -> "java/org/example/airgap/" + name + ".java"),
            Stream.of("resources/org/example/airgap/explored.json")).toArray(String[]::new);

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
    void writesAClassForEachFirstTwoWordsOfThePathInTheApplicationsAirgapPackageAndTheirRequests(
            @TempDir final Path folder) throws IOException {
        final Map<String, String> sources = written(folder, behaviour("GET /", 200),
                behaviour("GET /owners/1", 200), behaviour("GET /owners/1/edit", 200),
                behaviour("GET /vets.html", 200));
        assertAll(
                () -> assertThat(sources).containsOnlyKeys(FILES),
                () -> assertThat(sources.get("java/org/example/airgap/Requests.java"))
                        .startsWith("// Written by airgap's local start.")
                        .contains("package org.example.airgap;\n\nimport io.restassured.RestAssured;"),
                () -> assertThat(sources.get("java/org/example/airgap/owners/OwnersBehavioursTest.java")).contains(
                        "package org.example.airgap.owners;", "import org.example.ShopApplicationForTesting;",
                        "requests = new Requests(ShopApplicationForTesting.running().reset());",
                        "@Order(1)\n    @DisplayName(\"GET /owners/1: 200 OK\")\n    void getsOwners1() {")
                        .doesNotContain("Disabled"));
    }

    @Test
    void namesEachTestAsASentenceWithHowItWentAndTellsTwoAlikeApartByWhatTheySend(@TempDir final Path folder)
            throws IOException {
        final Map<String, String> sources = written(folder, sent("POST /owners/new", "\"firstName\":\"Ann\"", 200),
                sent("POST /owners/new", "\"lastName\":\"Lee\"", 200),
                sent("POST /owners/new", "\"lastName\":\"Day\"", 200),
                behaviour("GET /owners/{ownerId}", 404), behaviour("DELETE /owners", 405));
        final String source = sources.get("java/org/example/airgap/owners/OwnersNewBehavioursTest.java")
                + sources.get("java/org/example/airgap/owners/OwnersBehavioursTest.java");
        assertThat(source).contains("void postsOwnersNew() {", "void postsOwnersNewWithLastName() {",
                "void postsOwnersNewWithLastNameDay() {", "void getsOwnersByOwnerIdAndIsNotFound() {",
                "void deletesOwnersAndIsRefusedAsMethodNotAllowed() {",
                "assertAll(requests.upTo(0).send(\"POST\", \"/owners/new\",", "\"firstName=Ann\").answered(200,",
                "assertAll(requests.upTo(3).send(\"GET\", \"/owners/{ownerId}\",", "\"\").answered(404,");
    }

    @Test
    void writesAServerErrorDisabledWithWhyAndADateForTheDayItRuns(@TempDir final Path folder) throws IOException {
        final String source = written(folder, behaviour("GET /oups", 500),
                sent("POST /oups", "\"visitDate\":\"{today+1}\"", 200))
                .get("java/org/example/airgap/oups/OupsBehavioursTest.java");
        assertThat(source).contains("import org.junit.jupiter.api.Disabled;",
                "@Disabled(\"500 on H2 when explored: see local start's H2 compatibility verdicts\")",
                "void getsOupsAndFailsWithAServerError() {", "\"visitDate={today+1}\"");
    }

    @Test
    void cutsAPathWithTooManyBehavioursIntoNumberedClassesThatEachFitTheLinesAllowed(@TempDir final Path folder)
            throws IOException {
        final String[] many = new String[40];
        Arrays.setAll(many, at -> behaviour("GET /owners/" + at, 200));
        final Map<String, String> sources = written(folder, many);
        assertAll(
                () -> assertThat(sources).containsKeys("java/org/example/airgap/owners/OwnersBehavioursTest.java",
                        "java/org/example/airgap/owners/OwnersBehaviours2Test.java"),
                () -> assertThat(sources.values()).allMatch(source -> source.split("\n").length <= 150),
                () -> assertThat(sources.get("java/org/example/airgap/owners/OwnersBehaviours2Test.java"))
                        .doesNotContain("void getsOwners() {"));
    }

    @Test
    void writesNothingWithoutBehaviours(@TempDir final Path folder) throws IOException {
        assertThat(BehaviourTests.launching(folder.resolve("none.json").toFile(), MAIN)).isEmpty();
    }
}
