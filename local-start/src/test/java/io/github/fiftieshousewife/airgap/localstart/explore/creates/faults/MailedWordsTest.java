package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// The words of a message's text that read as a code: a digit or capitals, read below the headers only
class MailedWordsTest {

    @Test
    void readsTheCodesInAMessagesTextBelowItsHeaders() {
        assertAll(
                () -> assertThat(MailedWords.codesIn("Subject: Your LOGIN token\r\n\r\nHello lender.\r\n"
                        + "Your OTP login token is X7K2Q.\r\n")).containsExactly("X7K2Q"),
                () -> assertThat(MailedWords.codesIn("Subject: Code\n\nYour code is 482913, valid for ten minutes"))
                        .containsExactly("482913"),
                () -> assertThat(MailedWords.codesIn("Subject: Welcome\n\nThank you for joining")).isEmpty());
    }

    @Test
    void namesAFieldWhoseNameHasAWordOfTheMessagesText() {
        final String mail = "Subject: Your locale\n\nHello lender.\nYour OTP login token is X7K2Q.\n";
        assertAll(
                () -> assertThat(MailedWords.names(mail, "token")).isTrue(),
                () -> assertThat(MailedWords.names(mail, "otpToken")).isTrue(),
                () -> assertThat(MailedWords.names(mail, "OTPToken")).isTrue(),
                () -> assertThat(MailedWords.names(mail, "locale")).isFalse(),
                () -> assertThat(MailedWords.names(mail, "id")).isFalse());
    }
}
