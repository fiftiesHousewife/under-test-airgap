package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// One behaviour as a test method: its exact request and status as the display name, its place in the class as its
// order, and a check of its status and where it ended. One that failed with a server error is written disabled, with
// why, so the gap is counted while the run passes.
final class TestMethod {

    static final String JUPITER = "org.junit.jupiter.api";
    static final ClassName ASSERTIONS = ClassName.get(JUPITER, "Assertions");
    private static final Pattern RELATIVE_DATE = Pattern.compile("\\{today([+-]\\d++)?+}");

    private final ClassName requests;

    // requests: the generated Requests, in the test class's package
    TestMethod(final ClassName requests) {
        this.requests = requests;
    }

    MethodSpec of(final int order, final String name, final Map<?, ?> behaviour) {
        final String method = Values.text(behaviour, "method", "GET");
        final String address = Values.text(behaviour, "address", "/");
        final int status = Values.number(behaviour, "status", 0);
        final MethodSpec.Builder test = MethodSpec.methodBuilder(name)
                .addAnnotation(ClassName.get(JUPITER, "Test"))
                .addAnnotation(AnnotationSpec.builder(ClassName.get(JUPITER, "Order")).addMember("value", "$L", order)
                        .build())
                .addAnnotation(AnnotationSpec.builder(ClassName.get(JUPITER, "DisplayName"))
                        .addMember("value", "$S", method + " " + address + ": " + Statuses.shown(status)).build());
        if (Statuses.isServerError(status)) {
            test.addAnnotation(disabled(method + " " + address, status));
        }
        return test.addCode(body(behaviour, method, address)).build();
    }

    private CodeBlock body(final Map<?, ?> behaviour, final String method, final String address) {
        return CodeBlock.builder()
                .addStatement("final $T ended = requests.send($S, $S, $T.values($L))",
                        requests.nestedClass(EndedType.NAME), method, address, requests,
                        CodeBlock.join(valuesOf(behaviour), ", "))
                .addStatement("$T.assertAll(() -> $T.assertEquals($L, ended.status()),\n() -> $T.assertEquals($S,"
                        + " ended.at()))", ASSERTIONS, ASSERTIONS, Values.number(behaviour, "status", 0), ASSERTIONS,
                        Values.text(behaviour, "ended_at", address))
                .build();
    }

    private static AnnotationSpec disabled(final String request, final int status) {
        return AnnotationSpec.builder(ClassName.get(JUPITER, "Disabled")).addMember("value", "$S", request
                + " answered " + Statuses.shown(status) + " on H2 when the explorer sent it: see local start's H2"
                + " compatibility verdicts for the statement H2 rejected").build();
    }

    // Each value's name and its Java: as sent, a date made on the day the test runs, or a given value read then
    private List<CodeBlock> valuesOf(final Map<?, ?> behaviour) {
        final List<CodeBlock> values = new ArrayList<>();
        Values.map(behaviour, "values").forEach((name, value) -> {
            values.add(CodeBlock.of("$S", String.valueOf(name)));
            values.add(javaOf(String.valueOf(value)));
        });
        Values.texts(behaviour, "given").forEach(name -> {
            values.add(CodeBlock.of("$S", name));
            values.add(CodeBlock.of("$T.given($S)", requests, name));
        });
        return values;
    }

    private CodeBlock javaOf(final String value) {
        final Matcher date = RELATIVE_DATE.matcher(value);
        if (!date.matches()) {
            return CodeBlock.of("$S", value);
        }
        return CodeBlock.of("$T.date($L)", requests,
                date.group(1) == null ? 0 : Integer.parseInt(date.group(1).replace("+", "")));
    }
}
