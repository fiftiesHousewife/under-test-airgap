package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;

public class Mapped {

    public void find(final int id) {
        if (id < 0) {
            throw new NotFound();
        }
    }

    public static final class NotFound extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }

    public static final class NotFoundMapper implements ExceptionMapper<NotFound> {

        @Override
        public Response toResponse(final NotFound exception) {
            return Response.status(404).entity("error.msg.resource.not.found").build();
        }
    }
}
