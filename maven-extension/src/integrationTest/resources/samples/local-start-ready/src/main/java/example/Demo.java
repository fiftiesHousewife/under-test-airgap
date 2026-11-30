package example;

/** An application that starts, says so as Spring Boot does, and runs until it is stopped, reaching nothing. */
public final class Demo {

    private Demo() {
    }

    public static void main(final String[] arguments) throws InterruptedException {
        System.out.println("Started Demo in 0.1 seconds");
        Thread.sleep(60_000);
    }
}
