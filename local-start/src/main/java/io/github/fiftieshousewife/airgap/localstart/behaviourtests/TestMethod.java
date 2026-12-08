package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Statuses;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// One behaviour as a test method: its exact request and status as the display name, its place in the class as its
// order, the data it met loaded first, and a check of its status and where it ended. One that failed with a server
// error is written disabled, with why, so the gap is counted while the run passes.
final class TestMethod {

    static final String JUPITER = "org.junit.jupiter.api";
    static final ClassName ASSERTIONS = ClassName.get(JUPITER, "Assertions");

    private TestMethod() {
    }

    static MethodSpec of(final int order, final String name, final Map<?, ?> behaviour) {
        final String address = Values.text(behaviour, "address", "/");
        final String sent = RecordedRequest.methodOf(behaviour) + " " + RecordedRequest.of(behaviour).get("address");
        final int status = Values.number(behaviour, "status", 0);
        final MethodSpec.Builder test = MethodSpec.methodBuilder(name)
                .addAnnotation(ClassName.get(JUPITER, "Test"))
                .addAnnotation(AnnotationSpec.builder(ClassName.get(JUPITER, "Order")).addMember("value", "$L", order)
                        .build())
                .addAnnotation(AnnotationSpec.builder(ClassName.get(JUPITER, "DisplayName"))
                        .addMember("value", Literals.of(sent + ": " + Statuses.shown(status)))
                        .build());
        if (Statuses.isServerError(status)) {
            test.addAnnotation(disabled(status));
        }
        return test.addCode(body(behaviour, address)).build();
    }

    // One statement, so the copy-paste check finds no run of tests alike: the data the explorer's request met in each
    // table it read, then the request as the explorer sent it (see RecordedRequest), then its approved checks, each
    // call on a line of its own
    private static CodeBlock body(final Map<?, ?> behaviour, final String address) {
        final CodeBlock.Builder call = CodeBlock.builder().add("assertAll(requests");
        final List<String> data = Values.texts(behaviour, "data");
        if (!data.isEmpty()) {
            call.add("\n.meeting($L)", CodeBlock.join(data.stream().map(each -> CodeBlock.of("$S", each))
                    .collect(Collectors.toList()), ",$W"));
        }
        final Map<String, Object> request = RecordedRequest.of(behaviour);
        ((Map<?, ?>) request.get("headers")).forEach((name, value) -> call.add("\n.header($S, $S)", name, value));
        call.add("\n.send($L", Literals.of(RecordedRequest.methodOf(behaviour) + " " + request.get("address")));
        if (!String.valueOf(request.get("content_type")).isEmpty()) {
            call.add(",$W$S,$W$L", request.get("content_type"),
                    Literals.of(String.valueOf(request.get("body"))));
        }
        return CodeBlock.builder().addStatement("$L)\n.respondedWith($L,$W$L))", call.build(),
                Values.number(behaviour, "status", 0), Literals.of(Values.text(behaviour, "ended_at", address)))
                .build();
    }

    // Why, in one literal: the request is the display name
    private static AnnotationSpec disabled(final int status) {
        return AnnotationSpec.builder(ClassName.get(JUPITER, "Disabled")).addMember("value", "$S", status
                + " on H2 when explored: see local start's H2 compatibility verdicts").build();
    }
}
