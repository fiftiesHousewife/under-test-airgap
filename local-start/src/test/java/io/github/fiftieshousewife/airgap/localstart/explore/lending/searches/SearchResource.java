package io.github.fiftieshousewife.airgap.localstart.explore.lending.searches;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

// The small lending API's search as a JAX-RS resource declares it, read from its class file only: the search reads its
// body into AdHocQuery, beside the class the API document's schema is made from
@Path("/search")
@SuppressFBWarnings(value = "JAXRS_ENDPOINT", justification = "Read only as a class file, never served")
public class SearchResource {

    @POST
    @Path("/advance")
    public String advancedSearch(final AdHocQuery query) {
        return String.valueOf(query);
    }
}
