package io.github.fiftieshousewife.airgap.standins.mail;

import java.io.IOException;
import java.time.Clock;
import javax.net.ssl.SSLContext;
import lombok.Value;

/**
 * How a mail stand-in takes TLS: the run's context, taken whenever a client opens in TLS; and whether STARTTLS is
 * offered, only where the application trusts the stand-in's certificate, as a client that enables STARTTLS without
 * requiring it upgrades when offered and then fails on a certificate it doesn't trust, where plain text would do.
 */
@Value
public class MailTls {

    SSLContext context;
    boolean offered;

    /**
     * A context with a key and a certificate for this machine, made now and held only in memory.
     *
     * @param clock the clock the certificate's dates are read from
     * @return the context, which each server of a run can share
     * @throws IOException if the JDK can't make the key or the certificate
     */
    public static SSLContext certified(final Clock clock) throws IOException {
        return LocalCertificate.context(clock);
    }
}
