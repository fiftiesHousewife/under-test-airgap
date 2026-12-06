package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;
import javax.lang.model.element.Modifier;

// The generated Requests' sending: the request with its values, each redirect followed by hand so where it ended is
// known, and the values encoded as the explorer's browser encoded them.
final class RequestsSending {

    private static final ClassName REST_ASSURED = ClassName.get("io.restassured", "RestAssured");
    private static final ClassName RESPONSE = ClassName.get("io.restassured.response", "Response");
    private static final ClassName SPECIFICATION = ClassName.get("io.restassured.specification",
            "RequestSpecification");

    private RequestsSending() {
    }

    static List<MethodSpec> methods(final ClassName ended) {
        return Arrays.asList(send(ended), spec(), url(), isRedirect(), relative(), encodedValues(), encodedText());
    }

    private static MethodSpec send(final ClassName ended) {
        return MethodSpec.methodBuilder("send").returns(ended)
                .addParameter(String.class, "method", Modifier.FINAL)
                .addParameter(String.class, "address", Modifier.FINAL)
                .addParameter(RequestsType.NAMED_VALUES, "values", Modifier.FINAL)
                .addStatement("final boolean form = $S.equals(method) && !values.isEmpty()", "POST")
                .addStatement("$T at = url(form || values.isEmpty() ? address : address + $S + encoded(values))",
                        URI.class, "?")
                .addStatement("$T first = spec()", SPECIFICATION)
                .beginControlFlow("if (form)")
                .addStatement("first = first.contentType(FORM).body(encoded(values))").endControlFlow()
                .addStatement("$T response = first.request(method, at)", RESPONSE)
                .beginControlFlow("for (int redirects = 0; redirects < MOST_REDIRECTS && isRedirect(response);"
                        + " redirects++)")
                .addStatement("at = at.resolve(response.getHeader($S))", "Location")
                .addStatement("response = spec().get(at)").endControlFlow()
                .addStatement("return new $T(response.getStatusCode(), relative(at))", ended).build();
    }

    private static MethodSpec spec() {
        return MethodSpec.methodBuilder("spec").addModifiers(Modifier.PRIVATE).returns(SPECIFICATION)
                .addStatement("return $T.given().urlEncodingEnabled(false).redirects().follow(false).filter(cookies)",
                        REST_ASSURED).build();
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
                .addStatement("return status >= 300 && status < 400 && response.getHeader($S) != null", "Location")
                .build();
    }

    private static MethodSpec relative() {
        return MethodSpec.methodBuilder("relative").addModifiers(Modifier.PRIVATE).returns(String.class)
                .addJavadoc("Where a request ended, from the application's root, without a session id in its path.\n")
                .addParameter(URI.class, "at", Modifier.FINAL)
                .addStatement("final String path = at.getRawPath().substring(Math.min(at.getRawPath().length(),"
                        + " base.getRawPath().length() - 1)).replaceFirst($S, $S)", "(?i);jsessionid=[^/]*", "")
                .addStatement("return at.getRawQuery() == null ? path : path + $S + at.getRawQuery()", "?").build();
    }

    private static MethodSpec encodedValues() {
        return MethodSpec.methodBuilder("encoded").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(RequestsType.NAMED_VALUES, "values", Modifier.FINAL)
                .addStatement("final $T joined = new $T($S)", StringJoiner.class, StringJoiner.class, "&")
                .addStatement("values.forEach((name, value) -> joined.add(encoded(name) + $S + encoded(value)))", "=")
                .addStatement("return joined.toString()").build();
    }

    private static MethodSpec encodedText() {
        return MethodSpec.methodBuilder("encoded").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "text", Modifier.FINAL)
                .beginControlFlow("try")
                .addStatement("return $T.encode(text, $S).replace($S, $S)", URLEncoder.class, "UTF-8", "+", "%20")
                .nextControlFlow("catch ($T never)", UnsupportedEncodingException.class)
                .addStatement("throw new $T(never)", IllegalStateException.class).endControlFlow().build();
    }
}
