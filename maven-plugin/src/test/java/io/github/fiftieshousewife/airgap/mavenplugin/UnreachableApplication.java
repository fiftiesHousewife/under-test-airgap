package io.github.fiftieshousewife.airgap.mavenplugin;

import java.net.InetAddress;
import java.net.UnknownHostException;

// An application for the goal's test that can't start without a billing service nobody has stood in for.
public final class UnreachableApplication {

    private UnreachableApplication() {
    }

    // arguments: none
    public static void main(final String[] arguments) throws UnknownHostException {
        InetAddress.getByName("billing.example.invalid");
    }
}
