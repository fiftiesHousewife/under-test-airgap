package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

public class MemberNotActiveException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MemberNotActiveException() {
        super();
    }

    public MemberNotActiveException(final String expected) {
        super(expected);
    }
}
