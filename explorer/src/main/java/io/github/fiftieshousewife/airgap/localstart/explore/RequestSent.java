package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Collections;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.Builder;
import lombok.Getter;

// The request a behaviour sent, as the explorer sent it, for a test to send again: its address from the root with its
// query, its content type and body, empty if it had none, and the headers its operation added. A value the explore
// settings give is written as {given.<name>}, in quotes in a JSON body only if it was sent as text, and a date near
// the day it was sent as {today+n}: a test makes both when it runs, so neither a password nor a day is written.
@Builder(toBuilder = true)
@Getter
final class RequestSent {

    private final String address;
    @Builder.Default
    private final String contentType = "";
    @Builder.Default
    private final String body = "";
    @Builder.Default
    private final Map<String, String> headers = Collections.emptyMap();

    static RequestSent of(final Sent sent) {
        return builder().address(Urls.shown(Behaviour.plain(sent.getUrl().getFile())))
                .contentType(sent.getContentType()).body(Urls.shown(sent.getBody())).headers(sent.getHeaders())
                .build();
    }

    // The token a test fills with the value the explore settings give the field
    static String given(final String name) {
        return "{given." + name + "}";
    }

    // With each token its JSON body sent as a number, true or false, not as text, unquoted, so a test sends it with
    // the same type; sent is the body the request sent, with the values in place of the tokens each field has
    RequestSent typedAs(final String sent, final Map<String, String> values, final Map<String, String> tokens) {
        String typed = body;
        for (final Map.Entry<String, String> each : values.entrySet()) {
            final String token = tokens.get(each.getKey());
            if (!each.getValue().equals(token) && Pattern.compile("\"" + Pattern.quote(each.getKey())
                    + "\"\\s*:\\s*" + Pattern.quote(each.getValue()) + "(?=\\s*[,}\\]])").matcher(sent).find()) {
                typed = typed.replace("\"" + token + "\"", token);
            }
        }
        return toBuilder().body(typed).build();
    }

    // With each of the values, where they appear, written as the tokens given for them
    RequestSent tokened(final Map<String, String> tokens) {
        String inAddress = address;
        String inBody = body;
        for (final Map.Entry<String, String> each : tokens.entrySet()) {
            inAddress = inAddress.replace(each.getKey(), each.getValue());
            inBody = inBody.replace(each.getKey(), each.getValue());
        }
        return toBuilder().address(inAddress).body(inBody).build();
    }
}
