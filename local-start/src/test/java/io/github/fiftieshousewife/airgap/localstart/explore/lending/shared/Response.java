package io.github.fiftieshousewife.airgap.localstart.explore.lending.shared;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// A status and a JSON body, the errors as a lending application's API writes them, the database's own message included
public final class Response {

    private final int status;
    private final String body;

    Response(final int status, final String body) {
        this.status = status;
        this.body = body;
    }

    public static Response ok(final long id) {
        return new Response(200, JsonWriting.of(Collections.singletonMap("resourceId", id)));
    }

    public static Response mandatory(final String field) {
        return error(400, field, String.format(Locale.ROOT, "The parameter `%s` is mandatory.", field));
    }

    // The response to a body holding a field the create doesn't take, naming the first such field, if it holds one
    public static Optional<Response> unsupportedIn(final Map<?, ?> body, final Collection<String> taken) {
        return body.keySet().stream().filter(field -> !taken.contains(field)).findFirst()
                .map(field -> unsupported(String.valueOf(field), ""));
    }

    public static Response unsupported(final String field, final String why) {
        return error(400, field, String.format(Locale.ROOT, "The parameter %s is not supported%s.", field, why));
    }

    // As the application's handler of a row not found writes it: the field is the row's id, and the code names it
    public static Response bucketNotFound(final long id) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("developerMessage", String.format(Locale.ROOT, "Delinquency bucket with id `%d` is not found.", id));
        error.put("userMessageGlobalisationCode", "error.msg.delinquency.bucket.not.found");
        error.put("parameterName", "id");
        return new Response(404, JsonWriting.of(Collections.singletonMap("errors",
                Collections.singletonList(error))));
    }

    public static Response noOffice() {
        return new Response(403, JsonWriting.of(Collections.singletonMap("developerMessage",
                "The user has no office to record the visit at")));
    }

    public static Response missing(final String what, final Object id) {
        return error(404, "id", String.format(Locale.ROOT, "%s with identifier %s does not exist", what, id));
    }

    // As a JSON reader writes a number it couldn't parse: one error, at the top level
    public static Response notANumber(final String field, final String value) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("developerMessage", String.format(Locale.ROOT,
                "The parameter `%s` has value: %s which is not a valid number.", field, value));
        error.put("userMessageGlobalisationCode", "validation.msg.invalid.decimal.format");
        error.put("parameterName", field);
        return new Response(400, JsonWriting.of(error));
    }

    public static Response unsupportedValue(final String field, final String value) {
        return error(400, field, String.format(Locale.ROOT, "The query parameter %s has an unsupported value of: %s",
                field, value));
    }

    // Every error a validator gathered, in one 400
    public static Response invalid(final List<Map<String, Object>> errors) {
        return new Response(400, JsonWriting.of(Collections.singletonMap("errors", errors)));
    }

    // As a lending application's validator writes it, with its code
    public static Response tooLong(final String field, final int most) {
        return invalid(Collections.singletonList(new Errors("loanproduct").of(field, "exceeds.max.length",
                String.format(Locale.ROOT, "The parameter `%s` exceeds max length of %d.", field, most))));
    }

    // As a lending application writes a mail it couldn't send: the parameter is the address it was sending to
    public static Response mailFailed(final String address) {
        return error(400, address, "Sending email failed; is parameter email is invalid?");
    }

    // A unique key broken as the row was saved: the database's error, which names no field
    public static Response dataIntegrity(final String cause) {
        return error(403, "", cause == null ? "The request caused a data integrity issue to be fired by the database."
                : "Unknown data integrity issue with resource: " + cause);
    }

    // An entity sent to be made that holds an id already: the message key alone, naming no field
    public static Response idExists() {
        return error(400, "", "error.idexists");
    }

    public static Response noneFound(final String message) {
        return error(400, "", message);
    }

    public static Response ruleBroken(final String message) {
        return error(403, "", message);
    }

    // As an application's mapper writes a body its JSON reader couldn't read, naming no field
    public static Response invalidJson(final String message) {
        return error(400, "id", message);
    }

    public static Response notFound() {
        return new Response(404, "");
    }

    private static Response error(final int status, final String field, final String message) {
        final Map<String, Object> error = new LinkedHashMap<>();
        error.put("parameterName", field);
        error.put("developerMessage", message);
        return new Response(status, JsonWriting.of(Collections.singletonMap("errors",
                Collections.singletonList(error))));
    }

    public int getStatus() {
        return status;
    }

    public String getBody() {
        return body;
    }

    // A failure the small lending API's code throws where it finds it, carrying the response it gives, so the frame it
    // was thrown at is recorded as the agent records an application's (see ThrownRecord)
    public static final class Rejected extends RuntimeException {

        private static final long serialVersionUID = 1L;
        private final transient Response answer;

        public Rejected(final Response answer, final Throwable cause) {
            this(answer, "Validation errors exist.", cause);
        }

        public Rejected(final Response answer, final String message, final Throwable cause) {
            super(message, cause);
            this.answer = answer;
        }

        public Response response() {
            return answer;
        }
    }
}
