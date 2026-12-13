package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// A failure reaching another system, such as a mail server, is about a flag that switched the request onto that path,
// not about the address its text names
class OtherSystemTest {

    private static final String MAIL_FAILED = "Sending email failed; is parameter email is invalid?";
    private static final String REFUSED = "org.springframework.mail.MailSendException: Mail server connection failed\n"
            + "java.net.ConnectException: Connection refused";

    @Test
    void sendsAFlagSentTrueFalseAndKeepsTheFieldTheFailureNamesWhenTheRequestFailedReachingAMailServer() {
        final CreateTries tries = tries(fields(field("sendPasswordToEmail", "boolean", "true"),
                field("email", "string", "someone@example.org")));
        final Next next = tries.after(TryOutcome.builder().status(400).text(MAIL_FAILED).thrown(REFUSED).build());

        assertThat(next.getBody()).containsEntry("sendPasswordToEmail", "false")
                .containsEntry("email", "someone@example.org");
    }

    @Test
    void leavesOutTheFieldTheFailureNamesWhenNoConnectionFailed() {
        final CreateTries tries = tries(fields(field("sendPasswordToEmail", "boolean", "true"),
                field("email", "string", "someone@example.org")));
        final Next next = tries.after(TryOutcome.builder().status(400).text(MAIL_FAILED).build());

        assertThat(next.getBody()).doesNotContainKey("email");
    }
}
