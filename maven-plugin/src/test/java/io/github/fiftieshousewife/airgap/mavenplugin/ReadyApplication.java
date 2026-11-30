package io.github.fiftieshousewife.airgap.mavenplugin;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;

// An application for the goal's test: says it has started, as Spring Boot's log does, and runs until stopped.
public final class ReadyApplication {

    private ReadyApplication() {
    }

    // arguments: none
    public static void main(final String[] arguments) throws InterruptedException, UnsupportedEncodingException {
        try (PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8")) {
            out.println("Started ReadyApplication in 0.1 seconds");
            Thread.sleep(30_000);
        }
    }
}
