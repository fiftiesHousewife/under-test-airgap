package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.LinkedHashMap;
import java.util.Map;

// The fields a list's next page is asked for by, under the names the frameworks old applications use give them (a
// jQuery EasyUI grid's page and rows, Spring Data's page and size, offset and limit, and others), which a grid's script
// adds and no page names. An address that answered with JSON may be such a list, and a list's paged query may be one
// the application sends only when asked for a page: so it is given them all, to be tried again.
final class Paging {

    private static final Map<String, String> FIELDS = new LinkedHashMap<>();

    static {
        FIELDS.put("page", "1");
        FIELDS.put("rows", "10");
        FIELDS.put("size", "10");
        FIELDS.put("pageNumber", "1");
        FIELDS.put("pageSize", "10");
        FIELDS.put("offset", "0");
        FIELDS.put("limit", "10");
        FIELDS.put("start", "0");
    }

    private Paging() {
    }

    static void offer(final Route route, final Page page) {
        final String body = page.getBody().trim();
        final boolean json = body.startsWith("{") || body.startsWith("[");
        if (page.getStatus() / 100 == 2 && json && !route.getFields().keySet().containsAll(FIELDS.keySet())) {
            FIELDS.forEach(route::addField);
        }
    }
}
