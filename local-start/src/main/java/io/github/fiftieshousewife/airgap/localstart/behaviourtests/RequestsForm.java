package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.lang.model.element.Modifier;

// The generated class Form, which Requests and Explored use: a test's values as one form-encoded text,
// name=value&name=value, so each test is a line, with two kinds of value made when the test runs: {today+n}, a date
// kept relative to the day the explorer sent it, and {given}, a value the explore settings give, such as a login's
// password, read from airgap.value.<name>.
final class RequestsForm {

    static final String NAME = "Form";
    static final String GIVEN_VALUE = "{given}";
    static final Pattern RELATIVE_DATE = Pattern.compile("\\{today([+-]\\d++)?+}");

    private RequestsForm() {
    }

    static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addField(RequestsType.constant(Clock.class, "CLOCK", CodeBlock.of("$T.systemDefaultZone()",
                        Clock.class)))
                .addField(RequestsType.constant(Pattern.class, "RELATIVE_DATE", CodeBlock.of("$T.compile($S)",
                        Pattern.class, RELATIVE_DATE.pattern())))
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethods(Arrays.asList(valuesIn(), valueOf(), given(), coded())).build();
    }

    private static MethodSpec valuesIn() {
        return MethodSpec.methodBuilder("valuesIn").addModifiers(Modifier.STATIC)
                .returns(RequestsType.NAMED_VALUES).addParameter(String.class, "form", Modifier.FINAL)
                .addStatement("final $T values = new $T<>()", RequestsType.NAMED_VALUES, LinkedHashMap.class)
                .beginControlFlow("for (final String pair : form.isEmpty() ? new String[0] : form.split($S))", "&")
                .addStatement("final String name = coded(pair.substring(0, pair.indexOf('=')), false)")
                .addStatement("final String value = pair.substring(pair.indexOf('=') + 1)")
                .addComment("A plus is a plus: the tests write a space as %20")
                .addStatement("values.put(name, $S.equals(value) ? given(name)$W"
                        + ": valueOf(coded(value.replace($S, $S), false)))", GIVEN_VALUE, "+", "%2B")
                .endControlFlow().addStatement("return values").build();
    }

    private static MethodSpec valueOf() {
        return MethodSpec.methodBuilder("valueOf").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(String.class, "value", Modifier.FINAL)
                .addComment("A date kept relative to the day the explorer sent it, made on the day this runs")
                .addStatement("final $T date = RELATIVE_DATE.matcher(value)", Matcher.class)
                .beginControlFlow("if (!date.matches())").addStatement("return value").endControlFlow()
                .addStatement("final int days = date.group(1) == null ? 0 :$W$T.parseInt(date.group(1).replace($S,"
                        + " $S))", Integer.class, "+", "")
                .addStatement("return $T.now(CLOCK).plusDays(days).toString()", LocalDate.class).build();
    }

    private static MethodSpec given() {
        return MethodSpec.methodBuilder("given").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(String.class, "field", Modifier.FINAL)
                .addComment("Read from airgap.value.<field>, never written")
                .addStatement("return $T.getProperty($S + field, $S)", System.class, "airgap.value.", "").build();
    }

    // Text encoded as a browser encodes a form, a space as %20, or decoded
    private static MethodSpec coded() {
        return MethodSpec.methodBuilder("coded").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(String.class, "text", Modifier.FINAL).addParameter(boolean.class, "encoding",
                        Modifier.FINAL)
                .beginControlFlow("try")
                .addStatement("return encoding ? $T.encode(text, $S).replace($S, $S) :$W$T.decode(text, $S)",
                        URLEncoder.class, "UTF-8", "+", "%20", URLDecoder.class, "UTF-8")
                .nextControlFlow("catch ($T never)", UnsupportedEncodingException.class)
                .addStatement("throw new $T(never)", IllegalStateException.class).endControlFlow().build();
    }
}
