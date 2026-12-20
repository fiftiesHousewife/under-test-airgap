package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;

public class Mapped {

    public void find(final int id) {
        if (id < 0) {
            throw new NotFound();
        }
    }

    public void check(final int id) {
        if (id < 0) {
            throw new NotFound();
        }
        if (id > 1000) {
            throw new Broken();
        }
        unexpected(id);
    }

    private static void unexpected(final int id) {
        if (id == 7) {
            throw new IllegalStateException("unexpected");
        }
    }

    public static final class Broken extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }

    public static final class BrokenMapper implements ExceptionMapper<Broken> {

        @Override
        public Response toResponse(final Broken exception) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR).build();
        }
    }

    public static final class ArgumentMapper implements ExceptionMapper<IllegalArgumentException> {

        @Override
        public Response toResponse(final IllegalArgumentException exception) {
            return Response.status(Response.Status.BAD_REQUEST).build();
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
