package io.github.fiftieshousewife.airgap.standins.mail;

import java.io.Closeable;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * A mail stand-in for a component written for testing: an SMTP server on a port of this machine that keeps each
 * message in memory, so a generated test's login reads the code the application mailed. One runs on each port for the
 * life of the JVM, as the application it stands in for does. A setting whose name starts SETTING holds a stand-in's
 * address, smtp://localhost:port, by its system.
 */
public final class KeptMail implements MailSink, Closeable {

    public static final String SETTING = "airgap.mail-stand-in.";

    private static final Map<Integer, KeptMail> LISTENING = new HashMap<>();

    private final List<String> messages = Collections.synchronizedList(new ArrayList<String>());
    private MailServer server;

    private KeptMail() {
    }

    /**
     * The stand-in on the port, started once: in plain text, with TLS taken when a client opens in it, and STARTTLS
     * not offered, as an application with no setting to trust its certificate would fail on it.
     *
     * @param port the port the application sends its mail to
     * @return the stand-in listening there
     * @throws IOException if it can't listen there
     */
    public static KeptMail on(final int port) throws IOException {
        synchronized (LISTENING) {
            KeptMail kept = LISTENING.get(port);
            if (kept == null) {
                kept = new KeptMail();
                kept.server = MailServer.start(kept, new MailTls(MailTls.certified(Clock.systemUTC()), false), port);
                LISTENING.put(port, kept);
            }
            return kept;
        }
    }

    /**
     * Starts a stand-in at the address each setting whose name starts {@link #SETTING} holds, before the application
     * starts, so its first message has somewhere to go.
     *
     * @param settings the settings that stand in for each system
     * @throws IllegalStateException if a stand-in can't listen where its setting says, as the application can't start
     */
    public static void started(final Properties settings) {
        for (final String name : settings.stringPropertyNames()) {
            if (name.startsWith(SETTING)) {
                try {
                    on(URI.create(settings.getProperty(name)).getPort());
                } catch (IOException unlistened) {
                    throw new IllegalStateException(unlistened.getMessage(), unlistened);
                }
            }
        }
    }

    /** @return each stand-in started in this JVM */
    public static List<KeptMail> running() {
        synchronized (LISTENING) {
            return new ArrayList<>(LISTENING.values());
        }
    }

    @Override
    public void taken(final String from, final List<String> to, final String message) {
        messages.add(message);
    }

    /** @return how many messages it has taken */
    public int count() {
        return messages.size();
    }

    /** @return the codes in the newest message it took (see MailedCodes), or none */
    public List<String> newestCodes() {
        synchronized (messages) {
            return messages.isEmpty() ? Collections.<String>emptyList()
                    : MailedCodes.in(messages.get(messages.size() - 1));
        }
    }

    @Override
    public void close() {
        synchronized (LISTENING) {
            LISTENING.values().remove(this);
            server.close();
        }
    }
}
