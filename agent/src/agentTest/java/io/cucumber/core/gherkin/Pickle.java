package io.cucumber.core.gherkin;

import io.cucumber.plugin.event.Location;
import java.net.URI;
import java.util.List;

/** A stand-in for Cucumber's scenario, as its runner is given it, with the methods the agent reads. */
public interface Pickle {

    /** @return the feature file */
    URI getUri();

    /** @return where the scenario starts */
    Location getLocation();

    /** @return the scenario's name */
    String getName();

    /** @return its tags, the feature's among them */
    List<String> getTags();
}
