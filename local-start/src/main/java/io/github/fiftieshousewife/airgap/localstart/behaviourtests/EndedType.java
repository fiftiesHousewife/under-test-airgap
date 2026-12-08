package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.regex.Pattern;
import javax.lang.model.element.Modifier;

// The generated Ended, beside Requests: a request's status, where it ended once each redirect was followed, and
// a test's checks of both, whose messages name the request and show the start of what it responded.
final class EndedType {

    static final String NAME = "Ended";
    private static final ClassName RESPONSE = ClassName.get("io.restassured.response", "Response");
    private static final int MOST_SHOWN = 300;
    private static final int FIRST_REJECTED = 400;
    private static final ClassName EXECUTABLE = ClassName.get(TestMethod.JUPITER + ".function", "Executable");

    private EndedType() {
    }

    static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc("How a request ended: its status, and where, once each redirect was followed.\n")
                .addField(FieldSpec.builder(int.class, "MOST_SHOWN", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("$L", MOST_SHOWN).build())
                .addField(FieldSpec.builder(Pattern.class, "SLASHES", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("$T.compile($S)", Pattern.class, "/{2,}").build())
                .addField(String.class, "request", Modifier.PRIVATE, Modifier.FINAL)
                .addField(int.class, "statusCode", Modifier.PRIVATE, Modifier.FINAL)
                .addField(String.class, "endedAt", Modifier.PRIVATE, Modifier.FINAL)
                .addField(String.class, "responded", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(constructor()).addMethod(respondedWith()).addMethod(taken()).addMethod(plain()).build();
    }

    // Keeps the start of the response's body, for a failed check's message
    private static MethodSpec constructor() {
        return MethodSpec.constructorBuilder().addParameter(String.class, "request", Modifier.FINAL)
                .addParameter(RESPONSE, "response", Modifier.FINAL).addParameter(String.class, "endedAt",
                        Modifier.FINAL)
                .addStatement("this.request = request").addStatement("this.statusCode = response.getStatusCode()")
                .addStatement("this.endedAt = endedAt").addStatement("final String body = response.asString()")
                .addStatement("this.responded = body.length() > MOST_SHOWN ? body.substring(0, MOST_SHOWN) + $S"
                        + " : body", "...").build();
    }

    // A setup's request: it must be taken, a 2xx or a redirect followed to one
    private static MethodSpec taken() {
        return MethodSpec.methodBuilder("taken")
                .beginControlFlow("if (statusCode >= $L)", FIRST_REJECTED)
                .addStatement("throw new $T($S + request + $S + statusCode$W+ $S + responded)", AssertionError.class,
                        "airgap: the setup request ", " responded ", ": ")
                .endControlFlow().build();
    }

    // An address as compared: its path as sent, each run of slashes as one, since a server may close up a //; and its
    // query decoded as form data, since a space in it is + or %20 alike
    private static MethodSpec plain() {
        return MethodSpec.methodBuilder("plain").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "address", Modifier.FINAL)
                .addStatement("final int query = address.indexOf('?')")
                .addStatement("final String path = SLASHES.matcher(query < 0 ? address : address.substring(0, query))"
                        + ".replaceAll($S)", "/")
                .beginControlFlow("try")
                .addStatement("return query < 0 ? path : path + $T.decode(address.substring(query), $S)",
                        URLDecoder.class, "UTF-8")
                .nextControlFlow("catch ($T never)", UnsupportedEncodingException.class)
                .addStatement("throw new $T(never)", IllegalStateException.class).endControlFlow().build();
    }

    // The checks of a test: the status and where the request ended, as approved
    private static MethodSpec respondedWith() {
        return MethodSpec.methodBuilder("respondedWith").addModifiers(Modifier.PUBLIC)
                .returns(ArrayTypeName.of(EXECUTABLE))
                .addJavadoc("The checks that the request ended as approved, each saying which request it was.\n\n"
                        + "@param status the approved status\n@param at where the request ended, as approved\n"
                        + "@return the checks of both, for assertAll\n")
                .addParameter(int.class, "status", Modifier.FINAL).addParameter(String.class, "at", Modifier.FINAL)
                .addCode("return new $T[] {\n$>", EXECUTABLE)
                .addCode("() -> $T.assertEquals(status, statusCode,\n$>() -> $S + request + $S + responded),\n$<",
                        TestMethod.ASSERTIONS, "the status of ", ", which responded: ")
                .addCode("() -> $T.assertEquals(plain(at), plain(endedAt),\n$>() -> $S + request + $S + endedAt"
                        + " + $S + at)};\n$<$<", TestMethod.ASSERTIONS, "where ", " ended: at ", ", approved ")
                .build();
    }
}
