package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.stream.Collectors;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The mail stand-in takes a message in TLS, opened at once as SMTPS opens it or after STARTTLS, with a certificate for
// localhost and the loopback address; a plain client is offered STARTTLS
@Tag("no-sandbox")
@SuppressFBWarnings(value = {"WEAK_TRUST_MANAGER", "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE"}, justification = "A test"
        + " client of a stand-in on this machine, whose certificate the run made, its names read by the test; an"
        + " SSLSocketFactory makes SSLSockets")
class MailTlsTest {

    private static final List<String> MESSAGE = List.of("EHLO app", "MAIL FROM:<app@example.invalid>",
            "RCPT TO:<ada@example.invalid>", "DATA", "Subject: Your code", "", "Your code is 482913", ".", "QUIT");

    @Test
    void takesAMessageInTlsOpenedAtOnceOrAfterStartTls(@TempDir final Path root)
            throws IOException, GeneralSecurityException {
        try (StandInServers servers = MailServersTest.started(root)) {
            final String address = servers.address("mail");
            final List<String> plain = SmtpClient.send(address, List.of("EHLO app", "QUIT"));
            final List<String> atOnce = SmtpClient.sendInTls(address, MESSAGE, anyCertificate());
            final List<String> started = SmtpClient.sendAfterStartTls(address, MESSAGE, anyCertificate());
            assertAll(
                    () -> assertThat(plain).contains("250-STARTTLS"),
                    () -> assertThat(atOnce).contains("221 Bye").doesNotContain("250-STARTTLS"),
                    () -> assertThat(started).contains("220 Ready to start TLS", "221 Bye"),
                    () -> assertThat(Files.readAllLines(root.resolve(MailServers.LOG), StandardCharsets.UTF_8))
                            .hasSize(2).allMatch(line -> line.contains("Your code is 482913")),
                    () -> assertThat(namesOf(address)).contains("localhost", "127.0.0.1"));
        }
    }

    // The names the certificate the stand-in shows is for
    private static List<String> namesOf(final String address)
            throws IOException, GeneralSecurityException {
        final URI server = URI.create(address);
        try (SSLSocket socket = (SSLSocket) anyCertificate().getSocketFactory().createSocket(server.getHost(),
                server.getPort())) {
            socket.startHandshake();
            return names((X509Certificate) socket.getSession().getPeerCertificates()[0]);
        }
    }

    private static List<String> names(final X509Certificate certificate) throws CertificateParsingException {
        return certificate.getSubjectAlternativeNames().stream().map(name -> String.valueOf(name.get(1)))
                .collect(Collectors.toList());
    }

    private static SSLContext anyCertificate() throws GeneralSecurityException {
        final SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[] {new X509TrustManager() {
            @Override
            public void checkClientTrusted(final X509Certificate[] chain, final String type) {
                // A client's certificate isn't asked for
            }

            @Override
            public void checkServerTrusted(final X509Certificate[] chain, final String type) {
                // The stand-in's own certificate, whose names the test checks
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        }}, null);
        return context;
    }
}
