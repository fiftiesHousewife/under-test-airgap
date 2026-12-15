package example;

import java.net.InetAddress;
import java.net.UnknownHostException;

/** An application that reaches a billing service as it starts, and can't start without it. */
public final class Demo {

    private Demo() {
    }

    public static void main(final String[] arguments) throws UnknownHostException, InterruptedException {
        InetAddress.getByName("billing.example.invalid");
        System.out.println("Started Demo in 0.1 seconds");
        Thread.sleep(60_000);
    }
}
