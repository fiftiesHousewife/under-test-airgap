package example;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.junit.jupiter.api.Test;

class JupiterOnlyTest {

    @Test
    void refusesAConnectionToAnotherMachine() {
        final ConnectException refused = assertThrows(ConnectException.class, () -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress("192.0.2.1", 80), 2000);
            }
        });
        assertTrue(refused.getMessage().contains("refused by the airgap agent"), refused.getMessage());
    }
}
