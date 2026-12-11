package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

// A body with a number given at run time, unquoted, parses, and is written back with the token still unquoted
class TemplateBodyTest {

    @Test
    void keepsAnUnquotedGivenTokenUnquotedAndAQuotedOneQuoted() {
        final String body = "{\"officeId\":{given.officeId},\"locale\":\"{given.locale}\",\"date\":\"{today}\"}";
        final Map<?, ?> parsed = (Map<?, ?>) TemplateBody.parsed(body);
        assertThat(TemplateBody.written(parsed)).isEqualTo(body);
    }
}
