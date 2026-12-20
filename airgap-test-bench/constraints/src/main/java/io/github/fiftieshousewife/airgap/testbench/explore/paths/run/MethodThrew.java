package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

// The method a recipe runs threw: the exception's class is the answer
final class MethodThrew extends Exception {

    private static final long serialVersionUID = 1L;

    MethodThrew(final Throwable thrown) {
        super(thrown.getClass().getName(), thrown);
    }
}
