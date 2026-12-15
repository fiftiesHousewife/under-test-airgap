package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.codes;

import java.util.Map;

// A resource that reads each value from the query by its name and passes it to a service through its interface
public final class CodeResource {

    private final CodeService service;

    public CodeResource(final CodeService service) {
        this.service = service;
    }

    public boolean request(final Map<String, String> query) {
        return service.requested(query.get("deliveryMethod"));
    }

    public boolean validate(final Map<String, String> query) {
        return service.validated(query.get("token"));
    }
}
