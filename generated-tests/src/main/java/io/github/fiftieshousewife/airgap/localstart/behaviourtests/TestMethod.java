package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.JsonCode;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.Sending;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.Tokens;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.ServerErrorTests;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.BaseClassType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.ExpectedToFailType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.RedirectsType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.written.RowsWrittenCode;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Map;

// One behaviour as a test method, in RestAssured's given, when and then: the request as the explorer sent it (see
// RecordedRequest), with the class's session, its operation's headers, and its body, JSON written field by field;
// then its status, and where it ended if that wasn't where it was sent. The data it met the base class loads first.
final class TestMethod {

    static final ClassName REST_ASSURED = RedirectsType.REST_ASSURED;
    private static final String CONTENT_TYPE = "content_type";
    private static final ClassName MATCHERS = ClassName.get("org.hamcrest", "Matchers");

    private TestMethod() {
    }

    // json: the generated Json class, which writes a JSON body
    static MethodSpec of(final String name, final Map<?, ?> behaviour, final ClassName json) {
        final MethodSpec.Builder method = MethodSpec.methodBuilder(name)
                .addAnnotation(ClassName.get(BaseClassType.JUPITER, "Test"))
                .addAnnotation(displayName(Values.text(behaviour, BehaviourTests.DISPLAY_NAME, name)));
        final String fault = Values.text(behaviour, DocumentMismatchTests.EXPECTED_TO_FAIL, "");
        if (!fault.isEmpty()) {
            method.addAnnotation(AnnotationSpec.builder(ClassName.get(json.packageName(), ExpectedToFailType.NAME))
                    .addMember("value", "$S", fault).build());
        }
        method.addCode(given(behaviour, json)).addCode(whenThen(behaviour));
        return behaviour.containsKey(ServerErrorTests.EXPECTED_STATUS) ? method.build()
                : method.addCode(RowsWrittenCode.expected(behaviour)).build();
    }

    private static CodeBlock given(final Map<?, ?> behaviour, final ClassName json) {
        final Map<String, Object> request = RecordedRequest.of(behaviour);
        final CodeBlock.Builder given = CodeBlock.builder().add("$T.given()$>\n.spec(application())", REST_ASSURED);
        ((Map<?, ?>) request.get("headers")).forEach((name, value) -> given.add("\n.header($S, $S)", name, value));
        final String contentType = String.valueOf(request.get(CONTENT_TYPE));
        if (!contentType.isEmpty()) {
            given.add("\n.contentType($S)\n.body($L)", contentType,
                    body(contentType, String.valueOf(request.get("body")), json));
        }
        return given.add("$<\n").build();
    }

    // JSON field by field, if that writes it as sent; a form with each value encoded; anything else as it is
    private static CodeBlock body(final String contentType, final String body, final ClassName json) {
        if (contentType.contains("json")) {
            return JsonCode.of(body, json).orElseGet(() -> Tokens.of(body, ""));
        }
        return Tokens.of(body, contentType.contains("form") ? "encoded" : "");
    }

    private static CodeBlock whenThen(final Map<?, ?> behaviour) {
        final String address = String.valueOf(RecordedRequest.of(behaviour).get("address"));
        final CodeBlock.Builder then = CodeBlock.builder()
                .add(".when()$>\n.$L$<\n", Sending.of(RecordedRequest.methodOf(behaviour), address))
                .add(".then()$>\n.statusCode($L)", status(behaviour));
        Sending.endedElsewhere(address, Values.text(behaviour, "ended_at", address))
                .ifPresent(endedAt -> then.add("\n.header(ENDED_AT, $S)", endedAt));
        return then.add(";\n$<").build();
    }

    // The status the test expects: the behaviour's own, or any 4xx, or any 2xx, where it was a server error the
    // application caused (see ServerErrorTests)
    private static CodeBlock status(final Map<?, ?> behaviour) {
        final String expected = Values.text(behaviour, ServerErrorTests.EXPECTED_STATUS, "");
        final int lowest = "2xx".equals(expected) ? 200 : 400;
        return expected.isEmpty() ? CodeBlock.of("$L", Values.number(behaviour, "status", 0))
                : CodeBlock.of("$T.allOf($T.greaterThanOrEqualTo($L), $T.lessThan($L))", MATCHERS, MATCHERS, lowest,
                        MATCHERS, lowest + 100);
    }

    static AnnotationSpec displayName(final String text) {
        return AnnotationSpec.builder(ClassName.get(BaseClassType.JUPITER, "DisplayName")).addMember("value", "$S",
                text).build();
    }
}
