package io.github.fiftieshousewife.airgap.localstart.servers.mail;

// The address in a MAIL FROM or RCPT TO command's argument, as FROM:<a@b> SIZE=10 is
final class MailAddress {

    private MailAddress() {
    }

    static String of(final String argument) {
        final int open = argument.indexOf('<');
        final int close = argument.indexOf('>', open + 1);
        if (open >= 0 && close > open) {
            return argument.substring(open + 1, close);
        }
        final int colon = argument.indexOf(':');
        return argument.substring(colon + 1).trim();
    }
}
