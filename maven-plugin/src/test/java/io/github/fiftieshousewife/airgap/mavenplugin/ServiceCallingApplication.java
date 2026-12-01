package io.github.fiftieshousewife.airgap.mavenplugin;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

// An application for the goal's test that needs a service's data to start, as one fetching exchange rates at start
// would: it reads rates.url from the local profile, or else calls the real service, and says it has started only if
// the answer holds rates.
@SuppressFBWarnings(value = {"OS_OPEN_STREAM", "URLCONNECTION_SSRF_FD"},
        justification = "Standard output, and the test's own stand-in server")
public final class ServiceCallingApplication {

    private ServiceCallingApplication() {
    }

    // arguments: the start command's, among them the folder of the local profile
    public static void main(final String[] arguments) throws IOException, InterruptedException {
        final String rates = read(LocalProfile.ratesUrl(arguments) + "/rates");
        try (PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8")) {
            if (!rates.contains("GBP")) {
                out.println("no rates in " + rates);
                System.exit(1);
            }
            out.println("Started ServiceCallingApplication in 0.1 seconds");
            Thread.sleep(30_000);
        }
    }

    private static String read(final String url) throws IOException {
        try (InputStream body = URI.create(url).toURL().openStream()) {
            final ByteArrayOutputStream read = new ByteArrayOutputStream();
            for (int b = body.read(); b >= 0; b = body.read()) {
                read.write(b);
            }
            return new String(read.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
