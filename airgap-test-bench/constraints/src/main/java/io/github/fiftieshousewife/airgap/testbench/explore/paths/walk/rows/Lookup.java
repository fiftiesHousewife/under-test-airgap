package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

// A repository's find that a body field is passed to, and the entity it finds
final class Lookup {

    final String field;
    final String entity;

    Lookup(final String field, final String entity) {
        this.field = field;
        this.entity = entity;
    }
}
