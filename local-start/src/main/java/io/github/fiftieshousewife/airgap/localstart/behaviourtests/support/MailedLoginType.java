package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Modifier;

/**
 * The generated class MailedLogin, a RestAssured filter on every request a test sends, for an application the explorer
 * logged in to by a code it mailed, as two-factor login is: before a test's first request it replays the login the
 * setup fixture holds (schema/airgap-explore-login.schema.json), the code read from the mail stand-in (see KeptMail)
 * once a message newer than the ask has come, and sends the token in each header listed. A test's database is reset
 * after it, which ends the login, so the next test logs in again.
 */
public final class MailedLoginType {

    public static final String NAME = "MailedLogin";
    private static final String FILTER_PACKAGE = "io.restassured.filter";
    private static final TypeName LOGIN = ParameterizedTypeName.get(Map.class, String.class, Object.class);
    private static final TypeName REQUEST = ParameterizedTypeName.get(ClassName.get(Map.class),
            WildcardTypeName.subtypeOf(Object.class), WildcardTypeName.subtypeOf(Object.class));
    private static final String CODE_TOKEN = "{code}";
    private static final ClassName SELF = ClassName.bestGuess(NAME);

    private MailedLoginType() {
    }

    /** @return the filter, made with the plain session its login's requests are sent with, and the login */
    public static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addSuperinterface(ClassName.get(FILTER_PACKAGE, "Filter"))
                .addFields(MailedCodeMethods.constants())
                .addField(FieldSpec.builder(String.class, "current", Modifier.PRIVATE, Modifier.STATIC).build())
                .addField(FieldSpec.builder(SELF, "latest", Modifier.PRIVATE, Modifier.STATIC).build())
                .addField(RedirectsType.SPECIFICATION, "plain", Modifier.PRIVATE, Modifier.FINAL)
                .addField(LOGIN, "login", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE)
                        .addParameter(RedirectsType.SPECIFICATION, "plain", Modifier.FINAL)
                        .addParameter(LOGIN, "login", Modifier.FINAL)
                        .addStatement("this.plain = plain").addStatement("this.login = login").build())
                .addMethod(made())
                .addMethod(MethodSpec.methodBuilder("forget").addModifiers(Modifier.STATIC, Modifier.SYNCHRONIZED)
                        .addStatement("current = null").build())
                .addMethod(token()).addMethod(newCode())
                .addMethod(filter()).addMethod(loggedIn()).addMethod(asked()).addMethod(sent())
                .addMethods(MailedCodeMethods.all()).build();
    }

    // The filter made with the plain session its login's requests are sent with and the login, kept as the newest, for
    // the code and the token a test's request sends
    private static MethodSpec made() {
        return MethodSpec.methodBuilder("of").addModifiers(Modifier.STATIC, Modifier.SYNCHRONIZED).returns(SELF)
                .addParameter(RedirectsType.SPECIFICATION, "plain", Modifier.FINAL)
                .addParameter(LOGIN, "login", Modifier.FINAL)
                .addStatement("latest = new $T(plain, login)", SELF).addStatement("return latest").build();
    }

    // The token, the login replayed first where the last test's reset ended it; one at a time, as tests may run
    // together
    private static MethodSpec token() {
        return MethodSpec.methodBuilder("token").addModifiers(Modifier.STATIC, Modifier.SYNCHRONIZED)
                .returns(String.class).beginControlFlow("if (current == null)")
                .addStatement("current = latest.loggedIn()").endControlFlow().addStatement("return current").build();
    }

    // A new code, for a test of the login's own request that sends it back; asked for once the test has logged in, as
    // a later ask may end the code before it
    private static MethodSpec newCode() {
        return MethodSpec.methodBuilder("newCode").addModifiers(Modifier.STATIC, Modifier.SYNCHRONIZED)
                .returns(String.class).addStatement("token()").addStatement("return latest.asked()").build();
    }

    private static MethodSpec filter() {
        return RedirectsType.filterMethod()
                .addStatement("final String sent = token()")
                .beginControlFlow("for (final Object header : ($T<?>) login.get($S))", List.class, "headers")
                .addStatement("request.replaceHeader(String.valueOf(header), sent)").endControlFlow()
                .addStatement("return context.next(request, expected)").build();
    }

    // The token the validate request's response holds, once the mailed code is sent back
    private static MethodSpec loggedIn() {
        return MethodSpec.methodBuilder("loggedIn").addModifiers(Modifier.PRIVATE).returns(String.class)
                .addStatement("return sent(($T) login.get($S), asked()).jsonPath()$Z.getString($T.valueOf("
                        + "login.get($S)))", REQUEST, "validated", String.class, "token").build();
    }

    // Asks for a code, and the code mailed after the ask
    private static MethodSpec asked() {
        return MethodSpec.methodBuilder("asked").addModifiers(Modifier.PRIVATE).returns(String.class)
                .addStatement("final int before = mailed()")
                .addStatement("sent(($T) login.get($S), $S)", REQUEST, "asked", "")
                .addStatement("return code(before)").build();
    }

    private static MethodSpec sent() {
        return MethodSpec.methodBuilder("sent").addModifiers(Modifier.PRIVATE).returns(RedirectsType.RESPONSE)
                .addParameter(REQUEST, "request", Modifier.FINAL).addParameter(String.class, "code", Modifier.FINAL)
                .addStatement("final $T sending = $T.given().spec(plain)", RedirectsType.SPECIFICATION,
                        RedirectsType.REST_ASSURED)
                .addStatement("final String contentType = String.valueOf(request.get($S))", "content_type")
                .beginControlFlow("if (!contentType.isEmpty())")
                .addStatement("sending.contentType(contentType)$Z.body(String.valueOf(request.get($S)).replace($S,"
                        + " code))", "body", CODE_TOKEN).endControlFlow()
                .addStatement("final $T response = sending.request(String.valueOf(request.get($S)),$W"
                        + "String.valueOf(request.get($S)).replace($S, code))", RedirectsType.RESPONSE, "method",
                        "address", CODE_TOKEN)
                .beginControlFlow("if (response.getStatusCode() >= 400)")
                .addStatement("throw new AssertionError($S + request.get($S)$W+ $S + response.getStatusCode()"
                        + "$W+ $S + response.asString())", "airgap: the login's request ", "address", " responded ",
                        ": ").endControlFlow()
                .addStatement("return response").build();
    }
}
