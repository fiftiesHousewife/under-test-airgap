package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

public class Coded {

    public void find(final long id) {
        if (id > 1000) {
            throw new LoanNotFound(id);
        }
    }

    public static class PlatformException extends RuntimeException {

        private static final long serialVersionUID = 1L;
        final String code;

        PlatformException(final String code, final Object detail) {
            super(String.valueOf(detail));
            this.code = code;
        }
    }

    public static final class LoanNotFound extends PlatformException {

        private static final long serialVersionUID = 1L;

        LoanNotFound(final long id) {
            super("error.msg.loan.id.invalid", id);
        }
    }
}
