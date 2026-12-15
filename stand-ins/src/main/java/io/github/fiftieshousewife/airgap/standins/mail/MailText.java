package io.github.fiftieshousewife.airgap.standins.mail;

import java.util.Locale;

/** The parts of a mailed message's text a mail log keeps apart from it. */
public final class MailText {

    private static final String SUBJECT = "subject:";

    private MailText() {
    }

    /**
     * @param message the message as sent, headers first
     * @return the value of its Subject header, or "" for none; headers end at the first empty line
     */
    public static String subjectOf(final String message) {
        for (final String line : message.split("\r?\n", -1)) {
            if (line.isEmpty()) {
                return "";
            }
            if (line.toLowerCase(Locale.ROOT).startsWith(SUBJECT)) {
                return line.substring(SUBJECT.length()).trim();
            }
        }
        return "";
    }

    // A line of a message as sent, with the dot SMTP adds before a line that starts with one taken off
    static String unstuffed(final String line) {
        return line.startsWith("..") ? line.substring(1) : line;
    }
}
