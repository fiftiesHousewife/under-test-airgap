package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import javax.lang.model.element.Modifier;

// The generated Requests' sending: a request as the explorer sent it, with the explore settings' headers and the
// values Given fills, and any header its operation sends; each redirect followed by hand, so where it ended is known.
final class RequestsSending {

    private static final ClassName REST_ASSURED = ClassName.get("io.restassured", "RestAssured");
    private static final ClassName RESPONSE = ClassName.get("io.restassured.response", "Response");
    private static final ClassName SPECIFICATION = ClassName.get("io.restassured.specification",
            "RequestSpecification");

    private RequestsSending() {
    }

    static List<MethodSpec> methods(final ClassName self, final ClassName ended, final ClassName given) {
        return Arrays.asList(header(self), sendWithoutBody(ended), send(ended, given), withBody(given), followed(ended),
                isOnTheApplication(), keepsTheMethod(), spec(given), url(), isRedirect(), relative());
    }

    private static MethodSpec header(final ClassName self) {
        return MethodSpec.methodBuilder("header").addModifiers(Modifier.PUBLIC).returns(self)
                .addJavadoc("Adds a header to the next request only, as its operation sent it.\n\n"
                        + "@param name a header the next request's operation sends, such as {@code Accept}\n"
                        + "@param value what the header holds, such as {@code text/csv}\n@return this\n")
                .addParameter(String.class, "name", Modifier.FINAL).addParameter(String.class, "value", Modifier.FINAL)
                .addStatement("headers.put(name, value)").addStatement("return this").build();
    }

    private static MethodSpec sendWithoutBody(final ClassName ended) {
        return MethodSpec.methodBuilder("send").addModifiers(Modifier.PUBLIC).returns(ended)
                .addJavadoc("Sends a request with no body, following each redirect.\n\n@param request its method and"
                        + " its address from the application's root, such as {@code GET /orders?page=2}\n"
                        + "@return how it ended\n")
                .addParameter(String.class, "request", Modifier.FINAL)
                .addStatement("return send(request, $S, $S)", "", "").build();
    }

    private static MethodSpec send(final ClassName ended, final ClassName given) {
        return MethodSpec.methodBuilder("send").addModifiers(Modifier.PUBLIC).returns(ended)
                .addJavadoc("Sends a request with a body, following each redirect.\n\n@param request its method"
                        + " and its address from the application's root, such as {@code POST /orders}\n"
                        + "@param contentType its body's type\n@param body its body, with the values Given fills\n"
                        + "@return how it ended\n")
                .addParameter(String.class, "request", Modifier.FINAL)
                .addParameter(String.class, "contentType", Modifier.FINAL)
                .addParameter(String.class, "body", Modifier.FINAL)
                .addStatement("final int space = request.indexOf(' ')")
                .addStatement("final $T at = url($T.inAddress(request.substring(space + 1)))", URI.class, given)
                .addStatement("final String method = request.substring(0, space)")
                .addStatement("final $T sending = withBody(spec().headers(headers), contentType, body)", SPECIFICATION)
                .addStatement("headers.clear()")
                .addStatement("return followed(request, at, to -> sending.request(method, to))")
                .build();
    }

    private static MethodSpec withBody(final ClassName given) {
        return MethodSpec.methodBuilder("withBody").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(SPECIFICATION).addParameter(SPECIFICATION, "sending", Modifier.FINAL)
                .addParameter(String.class, "contentType", Modifier.FINAL)
                .addParameter(String.class, "body", Modifier.FINAL)
                .addStatement("return contentType.isEmpty() ? sending$W: sending.contentType(contentType).body("
                        + "$T.inBody(contentType, body))", given).build();
    }

    // Each redirect followed by hand, so where the request ended is known: a 307 or 308 sends the request again, method
    // and body, as a browser does, any other a GET; one to another host ends there, unsent
    private static MethodSpec followed(final ClassName ended) {
        return MethodSpec.methodBuilder("followed").addModifiers(Modifier.PRIVATE).returns(ended)
                .addParameter(String.class, "request", Modifier.FINAL)
                .addParameter(URI.class, "sentTo", Modifier.FINAL)
                .addParameter(ParameterizedTypeName.get(ClassName.get(Function.class), TypeName.get(URI.class),
                        RESPONSE), "again", Modifier.FINAL)
                .addStatement("$T response = again.apply(sentTo)", RESPONSE).addStatement("$T at = sentTo", URI.class)
                .beginControlFlow("for (int redirects = 0; redirects < MOST_REDIRECTS && isRedirect(response);"
                        + " redirects++)")
                .addStatement("at = at.resolve(response.getHeader($S))", "Location")
                .beginControlFlow("if (!isOnTheApplication(at))")
                .addStatement("return new $T(request, response, at.toString())", ended).endControlFlow()
                .addStatement("response = keepsTheMethod(response) ? again.apply(at) : spec().get(at)")
                .endControlFlow()
                .addStatement("return new $T(request, response, relative(at))", ended).build();
    }

    private static MethodSpec isOnTheApplication() {
        return MethodSpec.methodBuilder("isOnTheApplication").addModifiers(Modifier.PRIVATE).returns(boolean.class)
                .addParameter(URI.class, "at", Modifier.FINAL)
                .addStatement("return base.getHost().equals(at.getHost()) && base.getPort() == at.getPort()").build();
    }

    private static MethodSpec keepsTheMethod() {
        return MethodSpec.methodBuilder("keepsTheMethod").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(boolean.class).addParameter(RESPONSE, "response", Modifier.FINAL)
                .addStatement("return response.getStatusCode() == TEMPORARY_REDIRECT$W"
                        + "|| response.getStatusCode() == PERMANENT_REDIRECT")
                .build();
    }

    // Every request with the explore settings' headers and the class's cookies
    private static MethodSpec spec(final ClassName given) {
        return MethodSpec.methodBuilder("spec").addModifiers(Modifier.PRIVATE).returns(SPECIFICATION)
                .addStatement("return $T.given().urlEncodingEnabled(false).redirects().follow(false).filter(cookies)"
                        + "$W.headers($T.headers())", REST_ASSURED, given).build();
    }

    private static MethodSpec url() {
        return MethodSpec.methodBuilder("url").addModifiers(Modifier.PRIVATE).returns(URI.class)
                .addParameter(String.class, "address", Modifier.FINAL)
                .addStatement("return base.resolve(address.startsWith($S) ? address.substring(1) : address)", "/")
                .build();
    }

    private static MethodSpec isRedirect() {
        return MethodSpec.methodBuilder("isRedirect").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(boolean.class).addParameter(RESPONSE, "response", Modifier.FINAL)
                .addStatement("final int status = response.getStatusCode()")
                .addStatement("return status >= $T.HTTP_MULT_CHOICE && status < $T.HTTP_BAD_REQUEST$W"
                        + "&& response.getHeader($S) != null", HttpURLConnection.class, HttpURLConnection.class,
                        "Location")
                .build();
    }

    private static MethodSpec relative() {
        return MethodSpec.methodBuilder("relative").addModifiers(Modifier.PRIVATE).returns(String.class)
                .addParameter(URI.class, "at", Modifier.FINAL)
                .addComment("Where a request ended, from the application's root, without a session id in its path")
                .addStatement("final String path = SESSION_ID.matcher(at.getRawPath().substring($W"
                        + "Math.min(at.getRawPath().length(), base.getRawPath().length() - 1))).replaceFirst($S)", "")
                .addStatement("return at.getRawQuery() == null ? path : path + $S + at.getRawQuery()", "?").build();
    }
}
