package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

// A repository's find that a body field is passed to, the entity it finds, and the site that needs the field sent
final class Lookup {

    final String field;
    final String entity;
    final String neededFor;

    Lookup(final String field, final String entity) {
        this(field, entity, null);
    }

    private Lookup(final String field, final String entity, final String neededFor) {
        this.field = field;
        this.entity = entity;
        this.neededFor = neededFor;
    }

    Lookup sentFor(final String site) {
        return new Lookup(field, entity, site);
    }
}
