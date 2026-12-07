package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import java.net.URI;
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

    static List<MethodSpec> methods(final ClassName ended, final ClassName form) {
        return Arrays.asList(sendForm(ended, form), send(ended), followed(ended), spec(), url(), isRedirect(),
                relative(), encodedValues(form));
    }

    // A test's values as one form-encoded text, read by Form
    private static MethodSpec sendForm(final ClassName ended, final ClassName form) {
        return MethodSpec.methodBuilder("send").addModifiers(Modifier.PUBLIC).returns(ended)
                .addJavadoc("@param method the request's method, such as POST\n@param address its address from the"
                        + " application's root\n@param form its values, form-encoded\n@return how it ended\n")
                .addParameter(String.class, "method", Modifier.FINAL)
                .addParameter(String.class, "address", Modifier.FINAL)
                .addParameter(String.class, "form", Modifier.FINAL)
                .addStatement("return send(method, address, $T.valuesIn(form))", form).build();
    }

    private static MethodSpec send(final ClassName ended) {
        return MethodSpec.methodBuilder("send").returns(ended)
                .addParameter(String.class, "method", Modifier.FINAL)
                .addParameter(String.class, "address", Modifier.FINAL)
                .addParameter(RequestsType.NAMED_VALUES, "values", Modifier.FINAL)
                .addStatement("final boolean form = $S.equals(method) && !values.isEmpty()", "POST")
                .addStatement("final $T at = url(form || values.isEmpty() ? address :$Waddress + $S + encoded(values))",
                        URI.class, "?")
                .addStatement("final $T first = form ? spec().contentType(FORM).body(encoded(values)) : spec()",
                        SPECIFICATION)
                .addStatement("return followed(first.request(method, at), at)").build();
    }

    private static MethodSpec followed(final ClassName ended) {
        return MethodSpec.methodBuilder("followed").addModifiers(Modifier.PRIVATE).returns(ended)
                .addParameter(RESPONSE, "first", Modifier.FINAL).addParameter(URI.class, "sentTo", Modifier.FINAL)
                .addComment("Each redirect followed by hand, so where the request ended is known")
                .addStatement("$T response = first", RESPONSE).addStatement("$T at = sentTo", URI.class)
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
                .addParameter(URI.class, "at", Modifier.FINAL)
                .addComment("Where a request ended, from the application's root, without a session id in its path")
                .addStatement("final String path = SESSION_ID.matcher(at.getRawPath().substring($W"
                        + "Math.min(at.getRawPath().length(), base.getRawPath().length() - 1))).replaceFirst($S)", "")
                .addStatement("return at.getRawQuery() == null ? path : path + $S + at.getRawQuery()", "?").build();
    }

    private static MethodSpec encodedValues(final ClassName form) {
        return MethodSpec.methodBuilder("encoded").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(RequestsType.NAMED_VALUES, "values", Modifier.FINAL)
                .addStatement("final $T joined = new $T($S)", StringJoiner.class, StringJoiner.class, "&")
                .addStatement("values.forEach((name, value) -> joined.add($T.coded(name, true) + $S$W"
                        + "+ $T.coded(value, true)))", form, "=", form)
                .addStatement("return joined.toString()").build();
    }
}
