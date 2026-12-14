package io.github.fiftieshousewife.airgap.localstart.explore.lending.searches;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ServerError;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

// A search whose body is read into a class (see AdHocQuery), as an application binding JSON to its own classes does: a
// date not written as ISO writes it fails the whole body, with a message that names no field, though the body holds a
// date pattern of its own; a search with no dates to filter by reaches the loans the run made, whose expected totals
// are nothing, and its report divides by zero, a server error
public final class Searches {

    private static final String UNREAD = "The referenced JSON data is invalid, validate date format as yyyy-MM-dd or"
            + " other cases like String instead of Number";

    private Searches() {
    }

    public static Create of() {
        return Searches::search;
    }

    static Response search(final Map<?, ?> body) {
        final Object date = body.get("loanFromDate");
        if (date != null && !isIso(String.valueOf(date))) {
            return Response.noneFound(UNREAD);
        }
        if (date == null) {
            throw new Response.Rejected(ServerError.response(), new ArithmeticException("Division by zero"));
        }
        return Response.ok(1);
    }

    private static boolean isIso(final String date) {
        try {
            LocalDate.parse(date);
            return true;
        } catch (DateTimeParseException unread) {
            return false;
        }
    }
}
