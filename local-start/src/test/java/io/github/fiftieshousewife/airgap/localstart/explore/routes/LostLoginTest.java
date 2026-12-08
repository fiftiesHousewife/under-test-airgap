package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import org.junit.jupiter.api.Test;

// A run of 401s after a 2xx is a lost login; one from the start, or broken by any other status, isn't.
class LostLoginTest {

    // request: its method and the status it got, such as "DELETE 200"
    private static void sent(final LostLogin login, final String request, final int times) throws IOException {
        final URL url = URI.create("http://localhost:8080/api/users/1").toURL();
        final String[] methodAndStatus = request.split(" ");
        for (int each = 0; each < times; each++) {
            login.sent(new Route(methodAndStatus[0], url), new Page(url, Integer.parseInt(methodAndStatus[1]), ""));
        }
    }

    @Test
    void isLostAfterARunOfRefusalsThatFollowsAResponse() throws IOException {
        final LostLogin fromTheStart = new LostLogin();
        sent(fromTheStart, "GET 401", 30);
        final LostLogin broken = new LostLogin();
        sent(broken, "GET 200", 1);
        sent(broken, "GET 401", 20);
        sent(broken, "GET 404", 1);
        sent(broken, "GET 401", 20);
        final LostLogin lost = new LostLogin();
        sent(lost, "DELETE 200", 1);
        sent(lost, "GET 401", 25);
        assertAll(
                () -> assertThat(fromTheStart.isLost()).isFalse(),
                () -> assertThat(broken.isLost()).isFalse(),
                () -> assertThat(lost.isLost()).isTrue());
    }
}
