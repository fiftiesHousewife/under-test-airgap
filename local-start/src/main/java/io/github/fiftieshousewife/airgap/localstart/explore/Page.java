package io.github.fiftieshousewife.airgap.localstart.explore;

import java.net.URL;
import lombok.Value;

// What one request got back: the address it ended at, after any redirect, its status, and its body as text.
@Value
class Page {
    URL url;
    int status;
    String body;

    boolean isJson() {
        final String text = body.trim();
        return text.startsWith("{") || text.startsWith("[");
    }
}
