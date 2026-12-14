package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;

// A connection opened in TLS straight away, as SMTPS opens one, or in plain text, as SMTP does: a client of SMTPS
// sends its TLS handshake at once, while one of SMTP waits for the server's greeting. So the first byte, if one comes
// within a moment, says which: 0x16 opens a TLS handshake.
@SuppressFBWarnings(value = "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE", justification = "An SSLSocketFactory makes"
        + " SSLSockets")
final class TlsOpening {

    private static final int HANDSHAKE = 0x16;
    private static final int WAIT_MILLIS = 300;

    private final Socket socket;
    private final InputStream in;

    private TlsOpening(final Socket socket, final InputStream in) {
        this.socket = socket;
        this.in = in;
    }

    // The connection as it is to be read: in TLS if the client opened it so and a context can take it
    static TlsOpening of(final Socket connection, final SSLContext tls) throws IOException {
        final PushbackInputStream in = new PushbackInputStream(connection.getInputStream());
        final int first = firstByte(connection, in);
        if (first == HANDSHAKE && tls != null) {
            final SSLSocket secure = (SSLSocket) tls.getSocketFactory().createSocket(connection,
                    new ByteArrayInputStream(new byte[] {(byte) first}), true);
            secure.setUseClientMode(false);
            return new TlsOpening(secure, secure.getInputStream());
        }
        if (first >= 0) {
            in.unread(first);
        }
        return new TlsOpening(connection, in);
    }

    private static int firstByte(final Socket connection, final InputStream in) throws IOException {
        connection.setSoTimeout(WAIT_MILLIS);
        try {
            return in.read();
        } catch (SocketTimeoutException waiting) {
            return -1;
        } finally {
            connection.setSoTimeout(0);
        }
    }

    Socket opened() {
        return socket;
    }

    InputStream input() {
        return in;
    }

    boolean isSecure() {
        return socket instanceof SSLSocket;
    }
}
