package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

// A recipe that couldn't be run: a class or method the class path doesn't hold, or a value of the wrong type
final class RunFailed extends Exception {

    private static final long serialVersionUID = 1L;

    RunFailed(final String why) {
        super(why);
    }

    RunFailed(final Throwable cause) {
        super(cause);
    }
}
