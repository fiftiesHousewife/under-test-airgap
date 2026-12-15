package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import javax.net.ssl.SSLContext;
import lombok.Value;

// How a mail stand-in takes TLS: the run's context, taken whenever a client opens in TLS; and whether STARTTLS is
// offered, only where the application trusts the stand-in's certificate, as a client that enables STARTTLS without
// requiring it upgrades when offered and then fails on a certificate it doesn't trust, where plain text would do
@Value
class MailTls {

    SSLContext context;
    boolean offered;
}
