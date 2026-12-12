package io.github.fiftieshousewife.airgap.localstart.explore.lending;

// A failure the small lending API's code throws where it finds it, carrying the response it gives, so the frame it
// was thrown at is recorded as the agent records an application's (see ThrownRecord)
final class Rejected extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final transient Response answer;

    Rejected(final Response answer, final Throwable cause) {
        super("Validation errors exist.", cause);
        this.answer = answer;
    }

    Response response() {
        return answer;
    }
}
