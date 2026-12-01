package io.github.fiftieshousewife.airgap.gradle;

// The sample's JUnit Platform test class: one test whose lookup is refused, and a disabled one whose lookup is
// refused too and which then fails, so it runs only when disabled tests are switched back on, and fails the build
// unless failures are ignored.
final class JupiterSample {

    static final String TEST_CLASS = "package sample;\n"
            + "import org.junit.jupiter.api.Disabled;\n"
            + "import org.junit.jupiter.api.Test;\n"
            + "class JupiterTest {\n"
            + "    @Test\n"
            + "    void lookupIsRefused() {\n"
            + "        try {\n"
            + "            java.net.InetAddress.getByName(\"jupiter-test.invalid\");\n"
            + "            org.junit.jupiter.api.Assertions.fail(\"the lookup went ahead\");\n"
            + "        } catch (java.net.UnknownHostException e) {\n"
            + "            org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().contains(\"airgap\"));\n"
            + "        }\n"
            + "    }\n"
            + "    @Test\n"
            + "    @Disabled\n"
            + "    void disabledLookupFails() throws Exception {\n"
            + "        java.net.InetAddress.getByName(\"disabled-test.invalid\");\n"
            + "    }\n"
            + "}\n";

    private JupiterSample() {
    }
}
