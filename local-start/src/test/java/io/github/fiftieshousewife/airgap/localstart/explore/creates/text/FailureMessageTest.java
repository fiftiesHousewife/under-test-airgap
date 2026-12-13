package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// The message a console line shows for a failure: the one about this request, not the response's general one
class FailureMessageTest {

    private static final String VALIDATION = "{\"developerMessage\":\"The request was invalid.\","
            + "\"httpStatusCode\":\"400\",\"errors\":[{\"developerMessage\":\"The parameter `name` is mandatory.\","
            + "\"userMessageGlobalisationCode\":\"validation.msg.glaccount.name.cannot.be.blank\"}]}";

    @Test
    void showsTheFirstSentenceOfTheFirstErrorElseOfTheBodyElseTheText() {
        assertAll(
                () -> assertThat(FailureMessage.of(VALIDATION)).isEqualTo("The parameter `name` is mandatory."),
                () -> assertThat(FailureMessage.of("{\"timestamp\":\"2026-12-13T09:51:05.587Z\",\"status\":500,"
                        + "\"error\":\"Internal Server Error\",\"path\":\"/api/v1/hooks\"}"))
                        .isEqualTo("Internal Server Error"),
                () -> assertThat(FailureMessage.of("Bad gateway")).isEqualTo("Bad gateway"));
    }
}
