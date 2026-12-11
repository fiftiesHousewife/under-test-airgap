package io.github.fiftieshousewife.airgap.localstart.explore.creates;

/** One create, run against the application: each run sends its tries until it ends, or waits on a lookup. */
public interface CreateRun {

    /** @return the create, such as {@code POST /loans} */
    String name();

    /** @return how the tries ended, or the lookup they wait on */
    Next run();
}
