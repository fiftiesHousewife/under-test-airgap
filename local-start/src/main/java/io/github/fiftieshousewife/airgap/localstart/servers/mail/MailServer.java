package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import javax.net.ssl.SSLContext;

// A stand-in for a mail server: an SMTP server on this machine that takes every message it is sent and notes each in
// the mail log. It sends nothing on, so nothing leaves the machine.
@SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET",
        justification = "A stand-in on the loopback address, taking mail in plain text as a test's mail server does,"
                + " and in TLS as a client asks (see TlsOpening and SmtpSession)")
final class MailServer implements Closeable {

    private final ServerSocket socket;
    private final MailLog log;
    private final SSLContext tls;

    private MailServer(final ServerSocket socket, final MailLog log, final SSLContext tls) {
        this.socket = socket;
        this.log = log;
        this.tls = tls;
    }

    // Starts listening on a free port of this machine's loopback address, taking TLS with the context given
    static MailServer start(final MailLog log, final SSLContext tls) throws IOException {
        final MailServer server = new MailServer(new ServerSocket(0, 0, InetAddress.getLoopbackAddress()), log, tls);
        daemon(server::accept).start();
        return server;
    }

    // Where it listens, as smtp://host:port
    String address() {
        return "smtp://" + socket.getInetAddress().getHostAddress() + ":" + socket.getLocalPort();
    }

    int port() {
        return socket.getLocalPort();
    }

    private void accept() {
        while (!socket.isClosed()) {
            try {
                final Socket connection = socket.accept();
                daemon(() -> SmtpSession.over(connection, log, tls)).start();
            } catch (IOException closed) {
                // The server was closed, so it takes no more connections
            }
        }
    }

    private static Thread daemon(final Runnable work) {
        final Thread thread = new Thread(work, "airgap-mail-stand-in");
        thread.setDaemon(true);
        return thread;
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException closed) {
            // Already closed
        }
    }
}
