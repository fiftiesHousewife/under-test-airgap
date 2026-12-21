package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;

public class Refused {

    private final Saves.BranchRepository branches;

    public Refused(final Saves.BranchRepository branches) {
        this.branches = branches;
    }

    public Object create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        try {
            return saved(body);
        } catch (final RuntimeException e) {
            throw new Duplicate(e);
        }
    }

    public Object createThroughAHandler(final String text) {
        try {
            return saved(JsonParser.parseString(text).getAsJsonObject());
        } catch (final RuntimeException e) {
            refused(e);
            return null;
        }
    }

    public Object createEitherWay(final String text) {
        try {
            return saved(JsonParser.parseString(text).getAsJsonObject());
        } catch (final RuntimeException e) {
            if (e.getMessage() == null) {
                throw new Duplicate(e);
            }
            throw new IllegalStateException(e);
        }
    }

    public Object createThroughAMapping(final String text) {
        try {
            return saved(JsonParser.parseString(text).getAsJsonObject());
        } catch (final RuntimeException e) {
            throw mapped(e);
        }
    }

    private Object saved(final JsonObject body) {
        return branches.save(Saves.Branch.of(body.get("name").getAsString(), body.get("code").getAsString(), null));
    }

    private static void refused(final RuntimeException e) {
        throw new Duplicate(e);
    }

    private static IllegalStateException mapped(final RuntimeException e) {
        if (e instanceof IllegalArgumentException) {
            return new IllegalStateException(e);
        }
        return new Duplicate(e);
    }

    public static final class Duplicate extends IllegalStateException {

        private static final long serialVersionUID = 1L;

        Duplicate(final RuntimeException cause) {
            super(cause);
        }
    }

    public static final class DuplicateMapper implements ExceptionMapper<Duplicate> {

        @Override
        public Response toResponse(final Duplicate exception) {
            return Response.status(Response.Status.CONFLICT).build();
        }
    }
}
