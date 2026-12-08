package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// What each route is for, for naming the tests written from its behaviours: an operation's tag and summary from the
// API document, as Orders and Place an Order; else the handler the framework registered it with, as
// OwnerController.processUpdateOwnerForm, its class and its method, unless that is a framework's own, such as Spring
// Boot's actuator or a page of the API's document, which says nothing of the application; else nothing, and the
// tests are named from the path.
final class Subjects {

    private static final List<String> FRAMEWORKS = Arrays.asList("org.springframework.boot.",
            "org.springframework.web.", "org.springframework.data.rest.", "org.springdoc.", "springfox.",
            "io.swagger.", "org.glassfish.jersey.", "org.apache.cxf.");
    private final Map<String, String> handlers = new HashMap<>();

    private Subjects() {
    }

    static Subjects of(final File routes, final URL root) throws IOException {
        final Subjects subjects = new Subjects();
        RegisteredRoute.read(routes, root).forEach(route -> subjects.handlers.put(
                key(route.getMethod(), route.getUrl()), route.getHandler()));
        return subjects;
    }

    Behaviour about(final Behaviour behaviour, final Route route) {
        final Operation operation = route.getOperation();
        if (operation != null) {
            return behaviour.toBuilder().group(text(operation.getTag())).operation(text(operation.getSummary()))
                    .build();
        }
        final String registered = handlers.getOrDefault(key(route.getMethod(), route.getUrl()), "");
        final String handler = FRAMEWORKS.stream().anyMatch(registered::startsWith) ? "" : registered;
        final int dot = handler.lastIndexOf('.');
        if (dot < 0 || !isAMethod(handler.substring(dot + 1))) {
            return behaviour.toBuilder().group(simpleName(handler)).build();
        }
        return behaviour.toBuilder().group(simpleName(handler.substring(0, dot)))
                .operation(handler.substring(dot + 1)).build();
    }

    private static String key(final String method, final URL url) {
        return method.toUpperCase(Locale.ROOT) + " " + url.getPath();
    }

    private static boolean isAMethod(final String name) {
        return !name.isEmpty() && Character.isLowerCase(name.charAt(0));
    }

    private static String simpleName(final String type) {
        return type.substring(type.lastIndexOf('.') + 1);
    }

    private static String text(final String text) {
        return text == null ? "" : text;
    }
}
