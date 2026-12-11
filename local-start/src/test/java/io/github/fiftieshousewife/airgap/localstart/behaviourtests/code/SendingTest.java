package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.squareup.javapoet.CodeBlock;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A request is sent with each token as a path parameter, its arguments wrapped where a line runs long, and checked
// for where it ended only if that was elsewhere
class SendingTest {

    @Test
    void sendsEachTokenAsAPathParameterAndEncodesAnyOtherBrace() {
        assertAll(
                () -> assertThat(CodeBlock.builder().addStatement("$L", Sending.of("GET",
                        "/offices/{given.officeId}/staff?on={today-2}")).build().toString())
                        .isEqualToNormalizingWhitespace("get(\"/offices/{officeId}/staff?on={today}\","
                                + " encoded(givenValue(\"officeId\")), today(-2));"),
                () -> assertThat(Sending.of("DELETE", "/owners/{ownerId}").toString())
                        .isEqualTo("delete(\"/owners/%7BownerId%7D\")"),
                () -> assertThat(Sending.of("PROPFIND", "/files").toString())
                        .isEqualTo("request(\"PROPFIND\", \"/files\")"));
    }

    @Test
    void namesWhereARequestEndedOnlyIfThatWasElsewhere() {
        assertAll(
                () -> assertThat(Sending.endedElsewhere("/offices/{given.officeId}", "/offices/7")).isEmpty(),
                () -> assertThat(Sending.endedElsewhere("/owners//new?name=a%20b", "/owners/new?name=a b")).isEmpty(),
                () -> assertThat(Sending.endedElsewhere("/owners/new", "/owners/9"))
                        .isEqualTo(Optional.of("/owners/9")));
    }
}
