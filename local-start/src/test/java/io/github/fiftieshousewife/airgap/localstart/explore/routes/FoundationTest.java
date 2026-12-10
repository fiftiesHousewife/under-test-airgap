package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.net.MalformedURLException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A foundation run sends creates, updates and reads of one row by an id in the path; no delete, and no list
class FoundationTest {

    private static Route route(final String method, final String path) throws MalformedURLException {
        return new Route(method, Urls.of("http://localhost:8080" + path));
    }

    @Test
    void sendsCreatesUpdatesAndReadsByAnIdInThePath() throws MalformedURLException {
        final List<Route> routes = Arrays.asList(route("POST", "/loans"), route("PUT", "/loans/%7BloanId%7D"),
                route("GET", "/loans/%7BloanId%7D"), route("GET", "/loans"), route("DELETE", "/loans/%7BloanId%7D"));
        assertThat(routes.stream().filter(Foundation::sends).map(Route::key).collect(Collectors.toList()))
                .containsExactly("POST /loans", "PUT /loans/%7BloanId%7D", "GET /loans/%7BloanId%7D");
    }
}
