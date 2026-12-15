package io.github.fiftieshousewife.airgap.standins.mail;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.Closeable;
import java.io.IOException;
import java.net.BindException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Locale;

/**
 * A stand-in for a mail server: an SMTP server on this machine that takes every message it is sent and puts each in
 * its sink. It sends nothing on, so nothing leaves the machine.
 */
@SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET",
        justification = "A stand-in on the loopback address, taking mail in plain text as a test's mail server does,"
                + " and in TLS as a client asks (see TlsOpening and SmtpSession)")
public final class MailServer implements Closeable {

    private final ServerSocket socket;
    private final MailSink sink;
    private final MailTls tls;

    private MailServer(final ServerSocket socket, final MailSink sink, final MailTls tls) {
        this.socket = socket;
        this.sink = sink;
        this.tls = tls;
    }

    /**
     * Starts listening on the port of this machine's loopback address. A port the application dials, taken or needing
     * rights the run hasn't, as port 25 does, fails the start with why, as a free one elsewhere would take no mail.
     *
     * @param sink where each message goes
     * @param tls how TLS is taken
     * @param port the port, 0 for a free one
     * @return the server, listening
     * @throws IOException if it can't listen there
     */
    public static MailServer start(final MailSink sink, final MailTls tls, final int port) throws IOException {
        final MailServer server = new MailServer(listening(port), sink, tls);
        daemon(server::accept).start();
        return server;
    }

    private static ServerSocket listening(final int port) throws IOException {
        try {
            return new ServerSocket(port, 0, InetAddress.getLoopbackAddress());
        } catch (BindException taken) {
            throw new IOException(String.format(Locale.ROOT, "airgap: the mail stand-in can't listen on port %d, "
                    + "where the application sends its mail: %s. Stop what holds the port, or point the application "
                    + "at another with a setting of the system's", port, taken.getMessage()), taken);
        }
    }

    /** @return where it listens, as smtp://host:port */
    public String address() {
        return "smtp://" + socket.getInetAddress().getHostAddress() + ":" + socket.getLocalPort();
    }

    /** @return the port it listens on */
    public int port() {
        return socket.getLocalPort();
    }

    private void accept() {
        while (!socket.isClosed()) {
            try {
                final Socket connection = socket.accept();
                daemon(() -> SmtpSession.over(connection, sink, tls)).start();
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
