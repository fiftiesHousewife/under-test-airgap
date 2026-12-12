package io.github.fiftieshousewife.airgap.localstart.explore.lending;

// A failure the small lending API's code throws where it finds it, carrying the response it gives, so the frame it
// was thrown at is recorded as the agent records an application's (see ThrownRecord)
final class Refused extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final transient Response response;

    Refused(final Response response) {
        super("Validation errors exist.");
        this.response = response;
    }

    Response response() {
        return response;
    }
}
