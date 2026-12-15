package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

// A body with a number given at run time, unquoted, parses, and is written back with the token still unquoted; a
// body that isn't a JSON object reads as none
class TemplateBodyTest {

    @Test
    void keepsAnUnquotedGivenTokenUnquotedAndAQuotedOneQuoted() {
        final String body = "{\"officeId\":{given.officeId},\"locale\":\"{given.locale}\",\"date\":\"{today}\"}";
        final Map<?, ?> parsed = (Map<?, ?>) TemplateBody.parsed(body);
        assertThat(TemplateBody.written(parsed)).isEqualTo(body);
    }

    // A behaviour sent as text, a form, no body or a marker has no JSON object to read fields from
    @Test
    void readsNoObjectFromABodyThatIsntJson() {
        assertThat(Stream.of("", "agrqc7", "a=1&b=2", "{\"cut\":").map(body -> TemplateBody.objectIn(
                Map.of("request", Map.of("body", body))))).allMatch(Optional::isEmpty);
    }
}
