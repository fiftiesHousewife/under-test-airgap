package example;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.junit.Test;

public class OwnArgLineTest {

    @Test
    public void refusesAConnectionToAnotherMachine() throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("192.0.2.1", 80), 2000);
            fail("connected: the agent isn't on this test");
        } catch (ConnectException refused) {
            assertTrue(refused.getMessage(), refused.getMessage().contains("refused by the airgap agent"));
        }
        assertTrue("the module's own argLine is kept", "on".equals(System.getProperty("sample.flag")));
    }
}
