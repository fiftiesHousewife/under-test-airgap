package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.JsonCode;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.Sending;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.Tokens;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.BaseClassType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.ExpectedToFailType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.RedirectsType;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.List;
import java.util.Map;

// One behaviour as a test method, in RestAssured's given, when and then: the request as the explorer sent it (see
// RecordedRequest), with the class's session, its operation's headers, and its body, JSON written field by field;
// then its status, and where it ended if that wasn't where it was sent. The data it met the base class loads first.
// One that failed with a server error is written disabled, with why, so the gap is counted while the run passes.
final class TestMethod {

    static final ClassName REST_ASSURED = RedirectsType.REST_ASSURED;
    private static final String CONTENT_TYPE = "content_type";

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
        return method.addCode(given(behaviour, json)).addCode(whenThen(behaviour)).addCode(rowsAfter(behaviour))
                .build();
    }

    // Each table the request wrote, checked against the rows it held after the explorer's request (see RowsAfter)
    private static CodeBlock rowsAfter(final Map<?, ?> behaviour) {
        final List<String> states = Values.texts(behaviour, RowsAfter.KEY);
        return states.isEmpty() ? CodeBlock.of("") : CodeBlock.of("assertTablesHold($L);\n", states.stream()
                .map(state -> CodeBlock.of("$S", state)).collect(CodeBlock.joining(",$W")));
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
                .add(".then()$>\n.statusCode($L)", Values.number(behaviour, "status", 0));
        Sending.endedElsewhere(address, Values.text(behaviour, "ended_at", address))
                .ifPresent(endedAt -> then.add("\n.header(ENDED_AT, $S)", endedAt));
        return then.add(";\n$<").build();
    }

    static AnnotationSpec displayName(final String text) {
        return AnnotationSpec.builder(ClassName.get(BaseClassType.JUPITER, "DisplayName")).addMember("value", "$S",
                text).build();
    }
}
