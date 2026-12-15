package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import lombok.Value;

// Where a bound value no parameter sent came from: a key an insert generated, or a value read from a result, with the
// column it was in, and the parameter whose value the read looked up, if a parameter's value drove it; or no single
// place
@Value
class Origin {

    static final Origin UNEXPLAINED = new Origin("unexplained", "", null);

    String kind;
    String column;
    String field;

    String described() {
        return column.isEmpty() ? kind : kind + " " + column;
    }
}
