package io.github.fiftieshousewife.airgap.localstart.explore.declared.fixture.search;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import java.util.Collections;
import java.util.List;

// A JAX-RS resource whose search reads its body into a class of its own, beside a class written only to describe it
@Path("/v1/search")
@SuppressFBWarnings(value = "JAXRS_ENDPOINT", justification = "Read only as a class file, never served")
public class SearchResource {

    @GET
    public List<String> search(@QueryParam("query") final String query) {
        return Collections.singletonList(query);
    }

    @POST
    @Path("/advance")
    public List<String> advancedSearch(final AdHocSearch request) {
        return Collections.singletonList(String.valueOf(request));
    }

    @POST
    @Path("/{entity}/saved")
    public String saved(@PathParam("entity") final String entity, final String body) {
        return entity + body;
    }
}
