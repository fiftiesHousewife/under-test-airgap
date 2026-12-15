package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.CsrfTokenType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.MailedLoginType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.RedirectsType;
import java.net.URI;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Modifier;

// The generated Setup's sending: the session, every request sent at the application's address with the explore
// settings' headers, the class's cookies and the CSRF token among them (see CsrfTokenType), and each redirect followed
// by hand, the request and the response logged if a
// check fails, but never the login's headers or cookies; a setup request, sent as the explorer sent it and taken; and a
// test's data, loaded by its name
final class SetupSending {

    private static final String RESTASSURED = "io.restassured";
    private static final ClassName SPEC_BUILDER = ClassName.get(RESTASSURED + ".builder", "RequestSpecBuilder");
    private static final ClassName CONFIG = ClassName.get(RESTASSURED + ".config", "RestAssuredConfig");
    private static final ClassName REDIRECT_CONFIG = ClassName.get(RESTASSURED + ".config", "RedirectConfig");
    private static final ClassName LOG_CONFIG = ClassName.get(RESTASSURED + ".config", "LogConfig");
    private static final ClassName COOKIES = ClassName.get(RESTASSURED + ".filter.cookie", "CookieFilter");
    private static final int FIRST_REJECTED = 400;

    private SetupSending() {
    }

    static List<MethodSpec> methods(final ClassName given, final ClassName forTesting, final boolean login) {
        return Arrays.asList(spec(given, forTesting, login), send(), sent(given), requestAt(),
                load(forTesting, login ? given.peerClass(MailedLoginType.NAME) : null));
    }

    // The session: its filters, with the login by a mailed code first where each test replays one
    private static MethodSpec spec(final ClassName given, final ClassName forTesting, final boolean login) {
        return MethodSpec.methodBuilder("spec").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(RedirectsType.SPECIFICATION)
                .addStatement("final String address = $T.running().address()", forTesting)
                .addStatement("final $T base = $T.create(address.endsWith($S) ? address : address + $S)", URI.class,
                        URI.class, "/", "/")
                .addStatement("final $T plain = new $T()$Z.setBaseUri(base.getScheme() + $S + base.getRawAuthority())"
                        + "$Z.setBasePath(base.getRawPath().substring(0, base.getRawPath().length() - 1))"
                        + "$Z.setUrlEncodingEnabled(false)$Z.addHeaders($T.headers())$Z.addFilter(new $T())"
                        + "$Z.addFilter(new $T(base))"
                        + "$Z.setConfig($T.config().redirect($T.redirectConfig().followRedirects(false))"
                        + "$Z.logConfig($T.logConfig().enableLoggingOfRequestAndResponseIfValidationFails()"
                        + "$Z.blacklistHeader(\"Authorization\", \"Cookie\", \"Set-Cookie\")))"
                        + "$Z.build()", RedirectsType.SPECIFICATION, SPEC_BUILDER, "://", given, COOKIES,
                        ClassName.get(given.packageName(), CsrfTokenType.NAME), CONFIG,
                        REDIRECT_CONFIG, LOG_CONFIG)
                .addCode(session(given, login)).build();
    }

    // The session: the plain one, the login by a mailed code where each test replays one, and each redirect followed
    private static CodeBlock session(final ClassName given, final boolean login) {
        final CodeBlock mailed = login ? CodeBlock.of("$Z.addFilter($T.of(plain, SETUP.getMap($S)))",
                given.peerClass(MailedLoginType.NAME), "login") : CodeBlock.of("");
        return CodeBlock.builder().addStatement("return new $T().addRequestSpecification(plain)$L"
                + "$Z.addFilter(new $T(plain, base)).build()", SPEC_BUILDER, mailed,
                ClassName.get(given.packageName(), RedirectsType.NAME)).build();
    }

    private static MethodSpec send() {
        return MethodSpec.methodBuilder("send").addModifiers(Modifier.STATIC).varargs()
                .addParameter(RedirectsType.SPECIFICATION, "application", Modifier.FINAL)
                .addParameter(int[].class, "places", Modifier.FINAL)
                .addStatement("$T.stream(places).forEach(at -> sent(application, requestAt(at)))", Arrays.class)
                .build();
    }

    private static MethodSpec sent(final ClassName given) {
        return MethodSpec.methodBuilder("sent").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .addParameter(RedirectsType.SPECIFICATION, "application", Modifier.FINAL)
                .addParameter(SetupType.REQUEST, "request", Modifier.FINAL)
                .addStatement("final $T sending = $T.given().spec(application)", RedirectsType.SPECIFICATION,
                        RedirectsType.REST_ASSURED)
                .addStatement("(($T<?, ?>) request.getOrDefault($S, $T.emptyMap()))$Z.forEach((name, value) ->"
                        + " sending.header(String.valueOf(name), value))", Map.class, "headers", Collections.class)
                .addStatement("final String contentType = String.valueOf(request.getOrDefault($S, $S))",
                        "content_type", "")
                .beginControlFlow("if (!contentType.isEmpty())")
                .addStatement("sending.contentType(contentType).body($T.inBody(contentType,"
                        + " String.valueOf(request.get($S))))", given, "body")
                .endControlFlow()
                .addStatement("final $T response = sending.request(String.valueOf(request.get($S)),$W"
                        + "$T.inAddress(String.valueOf(request.get($S))))", RedirectsType.RESPONSE, "method", given,
                        "address")
                .addCode(failingOnRejection()).build();
    }

    private static CodeBlock failingOnRejection() {
        return CodeBlock.builder().beginControlFlow("if (response.getStatusCode() >= $L)", FIRST_REJECTED)
                .addStatement("throw new $T($S + request.get($S)$W+ $S + request.get($S) + $S$W"
                        + "+ response.getStatusCode() + $S + response.asString())", AssertionError.class,
                        "airgap: the setup request ", "method", " ", "address", " responded ", ": ")
                .endControlFlow().build();
    }

    private static MethodSpec requestAt() {
        return MethodSpec.methodBuilder("requestAt").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(SetupType.REQUEST).addParameter(int.class, "at", Modifier.FINAL)
                .addStatement("return REQUESTS.stream().filter(request -> (($T) request.get($S)).intValue() == at)"
                        + "$Z.findFirst()$Z.orElseThrow(() -> new $T($S + at + $S + FIXTURE))", Number.class, "at",
                        IllegalStateException.class, "airgap: no request ", " in ").build();
    }

    // The fixture beside a test class, named for it, holds the data each of its tests met, by the test's name, and the
    // tables its request writes, by its name with ~tablesWritten after it
    // Loading a test's data may remove the row of the token a class's setup logged in with, so the login is forgotten
    // after it, and the test logs in again
    private static MethodSpec load(final ClassName forTesting, final ClassName mailedLogin) {
        final TypeName tests = ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class),
                ParameterizedTypeName.get(List.class, String.class));
        return MethodSpec.methodBuilder("load").addModifiers(Modifier.STATIC)
                .addParameter(ParameterizedTypeName.get(ClassName.get(Class.class),
                        WildcardTypeName.subtypeOf(Object.class)), "test", Modifier.FINAL)
                .addParameter(String.class, "name", Modifier.FINAL)
                .addStatement("final $T fixture = test.getResource(test.getSimpleName() + $S)", URL.class, ".json")
                .addStatement("final $T tests = fixture == null ? $T.emptyMap()$W: $T.from(fixture).getMap($S)", tests,
                        Collections.class, SetupType.JSON_PATH, "$")
                .beginControlFlow("if (tests.containsKey(name))")
                .addStatement("$T.running().load(tests.get(name).toArray(new String[0]))", forTesting)
                .addCode(mailedLogin == null ? CodeBlock.of("") : CodeBlock.builder()
                        .addStatement("$T.forget()", mailedLogin).build()).endControlFlow()
                .addStatement("tablesWritten = tests.getOrDefault(name + $S, $T.emptyList()).toArray(new String[0])",
                        ClassFiles.TABLES_WRITTEN, Collections.class)
                .build();
    }
}
