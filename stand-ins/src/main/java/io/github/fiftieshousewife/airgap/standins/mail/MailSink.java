package io.github.fiftieshousewife.airgap.standins.mail;

import java.util.List;

/** Where a mail stand-in puts each message it takes: a log file under local start, memory in a generated test. */
public interface MailSink {

    /**
     * @param from the sender's address, from MAIL FROM
     * @param to each recipient's address, from RCPT TO
     * @param message the message as sent, headers and body, with its dots unstuffed
     */
    void taken(String from, List<String> to, String message);
}
