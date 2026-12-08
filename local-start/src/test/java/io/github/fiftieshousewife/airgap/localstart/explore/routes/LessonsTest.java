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
// saying a field's id names no row sends the field alone, and never with that id again.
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
        final Route route = Requests.of(ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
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
        final Route route = Requests.of(ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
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
        final Route route = Requests.of(ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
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
}
