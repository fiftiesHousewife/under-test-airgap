package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import javax.lang.model.element.Modifier;

// The generated Given's filling of a request's tokens, each value encoded for where it goes: in an address or a form,
// as a browser encodes it, a space as %20; in JSON, escaped as text. A token the explorer sent as a number or true or
// false is written unquoted in the body, so its value goes in as it is.
final class GivenFilling {

    private static final ParameterizedTypeName CODING = ParameterizedTypeName.get(UnaryOperator.class, String.class);

    private GivenFilling() {
    }

    static List<MethodSpec> methods() {
        return Arrays.asList(inAddress(), inBody(), filled(), valueFor(), today(), encoded(), escaped());
    }

    private static MethodSpec inAddress() {
        return MethodSpec.methodBuilder("inAddress").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(String.class, "address", Modifier.FINAL)
                .addStatement("return filled(address, Given::encoded)").build();
    }

    private static MethodSpec inBody() {
        return MethodSpec.methodBuilder("inBody").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(String.class, "contentType", Modifier.FINAL)
                .addParameter(String.class, "body", Modifier.FINAL)
                .beginControlFlow("if (contentType.contains($S))", "json")
                .addStatement("return filled(body, Given::escaped)").endControlFlow()
                .addStatement("return filled(body, contentType.contains($S) ? Given::encoded :$W$T.identity())",
                        "form", UnaryOperator.class).build();
    }

    private static MethodSpec filled() {
        return MethodSpec.methodBuilder("filled").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "text", Modifier.FINAL)
                .addParameter(CODING, "coding", Modifier.FINAL)
                .addStatement("final $T token = TOKEN.matcher(text)", Matcher.class)
                .addStatement("final StringBuffer filled = new StringBuffer()")
                .beginControlFlow("while (token.find())")
                .addStatement("token.appendReplacement(filled,$W$T.quoteReplacement(coding.apply(valueFor("
                        + "token.group(1)))))", Matcher.class)
                .endControlFlow().addStatement("token.appendTail(filled)")
                .addStatement("return filled.toString()").build();
    }

    private static MethodSpec valueFor() {
        return MethodSpec.methodBuilder("valueFor").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "token", Modifier.FINAL)
                .beginControlFlow("if (token.startsWith($S))", "given.")
                .addStatement("return value(token.substring($S.length()))", "given.").endControlFlow()
                .addStatement("final String days = token.substring($S.length()).replace($S, $S)", "today", "+", "")
                .addStatement("return today(days.isEmpty() ? 0 : $T.parseInt(days))", Integer.class).build();
    }

    private static MethodSpec today() {
        return MethodSpec.methodBuilder("today").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(int.class, "days", Modifier.FINAL)
                .addStatement("return $T.now(CLOCK).plusDays(days).toString()", LocalDate.class).build();
    }

    private static MethodSpec encoded() {
        return MethodSpec.methodBuilder("encoded").addModifiers(Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "value", Modifier.FINAL)
                .beginControlFlow("try")
                .addStatement("return $T.encode(value, $S).replace($S, $S)", URLEncoder.class, "UTF-8", "+", "%20")
                .nextControlFlow("catch ($T never)", UnsupportedEncodingException.class)
                .addStatement("throw new $T(never)", IllegalStateException.class).endControlFlow().build();
    }

    private static MethodSpec escaped() {
        return MethodSpec.methodBuilder("escaped").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "value", Modifier.FINAL)
                .addStatement("return value.replace($S, $S).replace($S, $S).replace($S, $S).replace($S, $S)"
                        + "$Z.replace($S, $S)", "\\", "\\\\", "\"", "\\\"", "\n", "\\n", "\r", "\\r", "\t", "\\t")
                .build();
    }
}
