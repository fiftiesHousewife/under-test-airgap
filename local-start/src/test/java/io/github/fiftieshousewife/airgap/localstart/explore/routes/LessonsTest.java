package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A 400 to an operation teaches a missing field, one not taken, and a value not valid, and says how many it hadn't
// learned before, each once a field however often it is said; a field whose value is the fault is never sent alone; a
// value struck off a field is never offered it again, unless every value was; a page's 400 teaches nothing. A 404
// saying a field's id names no row sends the field alone, and never with that id again. Values a 400 offers a field
// are its first candidates; a 415 to an operation with no body has it sent an empty JSON object.
class LessonsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/products\": {\"post\": {}}}}";
    private static final String RESPONSE = "{\"errors\": [{\"parameterName\": \"locale\"}, {\"parameterName\":"
            + " \"legacyFee\", \"developerMessage\": \"The parameter legacyFee is not supported.\"},"
            + " {\"parameterName\": \"repaymentEvery\", \"developerMessage\": \"The parameter repaymentEvery has"
            + " value: true which is invalid integer value\"}]}";

    private static Map<String, String> sent() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("legacyFee", "1");
        sent.put("repaymentEvery", "true");
        return sent;
    }

    @Test
    void learnsWhatA400ToAnOperationSays() throws IOException {
        final Route route = firstRoute();
        final Page page = new Page(URI.create("http://localhost:8080/products").toURL(), 400, RESPONSE);
        final Map<String, String> sent = sent();
        final Lessons lessons = new Lessons();
        final int learned = lessons.learned(route, page, sent);
        final int again = lessons.learned(route, page, sent);
        final int fromAPage = lessons.learned(new Route("POST", page.getUrl()), page, sent);
        assertAll(
                () -> assertThat(learned).isEqualTo(3),
                () -> assertThat(again).isZero(),
                () -> assertThat(fromAPage).isZero(),
                () -> assertThat(route.getFields()).containsKey("locale"),
                () -> assertThat(route.isOptional("legacyFee")).isTrue(),
                () -> assertThat(lessons.valid("repaymentEvery", Arrays.asList("true", "1"))).containsExactly("1"),
                () -> assertThat(lessons.valid("repaymentEvery", Collections.singletonList("true")))
                        .containsExactly("true"));
    }

    @Test
    void aFieldWhoseValueIsTheFaultIsNeverSentAloneAndEachLessonCountsOnce() throws IOException {
        final Route route = firstRoute();
        final Page badValue = new Page(route.getUrl(), 400, "{\"errors\": [{\"parameterName\": \"command\","
                + " \"developerMessage\": \"command has an unsupported value of: airgap\","
                + " \"code\": \"error.msg.command.unsupported\"}]}");
        final Page missing = new Page(route.getUrl(), 400, "{\"errors\": [{\"parameterName\": \"command\"}]}");
        final Lessons lessons = new Lessons();
        final int first = lessons.learned(route, badValue, Collections.singletonMap("command", "airgap"))
                + lessons.learned(route, missing, Collections.emptyMap());
        final int later = lessons.learned(route, badValue, Collections.singletonMap("command", "approve"))
                + lessons.learned(route, missing, Collections.emptyMap());
        assertAll(
                () -> assertThat(route.isOptional("command")).isFalse(),
                () -> assertThat(first).isEqualTo(2),
                () -> assertThat(later).isZero());
    }

    @Test
    void aFieldNamingARowThatIsntThereIsSentAloneAndNeverWithThatIdAgain() throws IOException {
        final Route route = firstRoute();
        route.addField("groupId", "1");
        final Page page = new Page(route.getUrl(), 404, "{\"errors\": [{\"developerMessage\": \"Group with"
                + " identifier 1 does not exist\"}]}");
        final Lessons lessons = new Lessons();
        final int learned = lessons.learned(route, page, Collections.singletonMap("groupId", "1"));
        assertAll(
                () -> assertThat(learned).isEqualTo(1),
                () -> assertThat(route.isOptional("groupId")).isTrue(),
                () -> assertThat(lessons.valid("groupId", Arrays.asList("1", "2"))).containsExactly("2"));
    }

    // An id in the path that names no row is never sent again, but the path's field is never left out
    @Test
    void anIdInThePathNamingARowThatIsntThereIsNeverSentAgain() throws IOException {
        final Route route = Requests.of(ApiDocument.operations("{\"openapi\": \"3.0.3\", \"paths\": {\"/groups/"
                + "{groupId}\": {\"get\": {\"parameters\": [{\"name\": \"groupId\", \"in\": \"path\","
                + " \"required\": true}]}}}}", Urls.of("http://localhost:8080/")).get(0), Collections.emptySet());
        final Page page = new Page(route.getUrl(), 404, "{\"errors\": [{\"developerMessage\": \"Group with"
                + " identifier 1 does not exist\"}]}");
        final Lessons lessons = new Lessons();
        lessons.learned(route, page, Collections.singletonMap("groupId", "1"));
        assertAll(
                () -> assertThat(route.isOptional("groupId")).isFalse(),
                () -> assertThat(lessons.valid("groupId", Arrays.asList("1", "2"))).containsExactly("2"));
    }

    // The values a 400 offers a field are its first candidates from then on, and count as a lesson once
    @Test
    void offersAFieldTheValuesA400OffersIt() throws IOException {
        final Route route = firstRoute();
        final Page page = new Page(route.getUrl(), 400, "{\"errors\": [{\"field\": \"accountType\", \"message\":"
                + " \"accountType must be one of [ 1, 2 ]\"}]}");
        final Lessons lessons = new Lessons();
        final Map<String, String> sent = Collections.singletonMap("accountType", "made-up");
        final int learned = lessons.learned(route, page, sent);
        assertAll(
                () -> assertThat(learned).isEqualTo(1),
                () -> assertThat(lessons.learned(route, page, sent)).isZero(),
                () -> assertThat(lessons.offeredTo("accountType")).containsExactly("1", "2"));
    }

    // A 415 to an operation sent with no body has it send an empty JSON object; to one with a body, nothing changes
    @Test
    void sendsAnEmptyJsonObjectAfterA415ToAnOperationWithNoBody() throws IOException {
        final Route route = firstRoute();
        final Page page = new Page(route.getUrl(), 415, "Unsupported Media Type");
        final Lessons lessons = new Lessons();
        final String before = Requests.of(route, Collections.emptyMap()).getContentType();
        final int learned = lessons.learned(route, page, Collections.emptyMap());
        final int again = lessons.learned(route, page, Collections.emptyMap());
        assertAll(
                () -> assertThat(before).isEqualTo("application/x-www-form-urlencoded"),
                () -> assertThat(learned).isEqualTo(1),
                () -> assertThat(again).isZero(),
                () -> assertThat(Requests.of(route, Collections.emptyMap()).getBody()).isEqualTo("{}"),
                () -> assertThat(Requests.of(route, Collections.emptyMap()).getContentType())
                        .isEqualTo("application/json"));
    }

    private static Route firstRoute() throws IOException {
        return Requests.of(ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
    }
}
