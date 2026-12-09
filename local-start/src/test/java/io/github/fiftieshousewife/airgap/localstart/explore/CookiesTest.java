package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Each cookie a response sets goes back in the Cookie header, the latest value of each name; and a CSRF token kept in
// an XSRF-TOKEN cookie, as Spring Security's CookieCsrfTokenRepository sets it, also goes back as X-XSRF-TOKEN
class CookiesTest {

    @Test
    void sendsEachCookieBackAndTheCsrfCookieAsItsHeaderToo() throws MalformedURLException {
        final Cookies cookies = new Cookies();
        cookies.keepFrom(setting("SESSION=first; Path=/", "XSRF-TOKEN=4f1c; Path=/"));
        cookies.keepFrom(setting("SESSION=second; HttpOnly"));
        final Map<String, String> expected = new LinkedHashMap<>();
        expected.put("X-XSRF-TOKEN", "4f1c");
        expected.put("Cookie", "SESSION=second; XSRF-TOKEN=4f1c");
        assertThat(cookies.headers()).containsExactlyEntriesOf(expected);
    }

    private static HttpURLConnection setting(final String... cookies) throws MalformedURLException {
        final URL url = URI.create("http://localhost:8080/").toURL();
        return new HttpURLConnection(url) {
            @Override
            public Map<String, List<String>> getHeaderFields() {
                return Collections.singletonMap("Set-Cookie", Arrays.asList(cookies));
            }

            @Override
            public void disconnect() {
                // Nothing was opened
            }

            @Override
            public boolean usingProxy() {
                return false;
            }

            @Override
            public void connect() {
                // Nothing to open
            }
        };
    }
}
