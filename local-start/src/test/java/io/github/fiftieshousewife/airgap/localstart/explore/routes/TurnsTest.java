package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import org.junit.jupiter.api.Test;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

// A name a response gives as missing stands for the fields inside it when it is an object or an array of them, as
// the body has no field of that name to send; any other name stands for itself
class TurnsTest {

    private static Route withAllocation() throws MalformedURLException {
        final Route route = new Route("POST", URI.create("http://localhost:8080/api/products").toURL());
        route.addField("name", "");
        route.addField("allocation.transactionType", "DEFAULT");
        route.addField("allocation.orders.rule", "PENALTY");
        route.addField("allocationNote", "");
        return route;
    }

    @Test
    void aMissingArrayOfObjectsStandsForTheFieldsInsideIt() throws MalformedURLException {
        final Route route = withAllocation();
        assertAll(
                () -> assertThat(Turns.fieldsIn(route, "allocation").collect(Collectors.toList()))
                        .containsExactly("allocation.transactionType", "allocation.orders.rule"),
                () -> assertThat(Turns.fieldsIn(route, "allocation.orders").collect(Collectors.toList()))
                        .containsExactly("allocation.orders.rule"),
                () -> assertThat(Turns.fieldsIn(route, "name").collect(Collectors.toList())).containsExactly("name"),
                () -> assertThat(Turns.fieldsIn(route, "currencyCode").collect(Collectors.toList()))
                        .containsExactly("currencyCode"));
    }
}
