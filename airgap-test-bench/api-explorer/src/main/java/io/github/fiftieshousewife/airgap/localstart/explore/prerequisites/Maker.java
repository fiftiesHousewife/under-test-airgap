package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lombok.Value;

// How a table's rows are made: by its creates, tried in turn, with how they were found; or by SQL when the
// application has none
@Value
class Maker {

    List<String> endpoints;
    How how;

    Maker(final Collection<String> endpoints, final How how) {
        this.endpoints = Collections.unmodifiableList(new ArrayList<>(endpoints));
        this.how = how;
    }

    // As the report writes it: POST /loanproducts (paired), or SQL
    String described() {
        return endpoints.isEmpty() ? "SQL" : String.join(" or ", endpoints) + " (" + how.named() + ")";
    }

    static Maker bySql() {
        return new Maker(Collections.emptyList(), How.SQL);
    }

    // How a maker was found
    enum How {
        MADE,
        PAIRED,
        SQL;

        String named() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
