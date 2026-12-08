package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

// A line of the SQL record the mapping reads: a statement run with the values bound to it, or a result it read
interface Recorded {

    String getSql();

    String getThread();
}
