package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLDecoder;
import java.util.Arrays;
import java.util.List;
import javax.lang.model.element.Modifier;

// The generated Redirects' reading of where a request went: whether a response redirects, and whether it keeps the
// method; whether an address is on the application; and where a request ended, from the application's root, without a
// session id, its slashes single and its query decoded, as the test compares it
final class RedirectsWhere {

    private RedirectsWhere() {
    }

    static List<MethodSpec> methods() {
        return Arrays.asList(endedAt(), isOnTheApplication(), keepsTheMethod(), isRedirect(), relative(), plain());
    }

    private static MethodSpec endedAt() {
        return MethodSpec.methodBuilder("endedAt").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(RedirectsType.RESPONSE).addParameter(RedirectsType.RESPONSE, "response", Modifier.FINAL)
                .addParameter(String.class, "at", Modifier.FINAL)
                .addStatement("return new $T().clone(response).setHeader($L.ENDED_AT, plain(at)).build()",
                        ClassName.get("io.restassured.builder", "ResponseBuilder"), BaseClassType.NAME).build();
    }

    private static MethodSpec isOnTheApplication() {
        return MethodSpec.methodBuilder("isOnTheApplication").addModifiers(Modifier.PRIVATE).returns(boolean.class)
                .addParameter(URI.class, "at", Modifier.FINAL)
                .addStatement("return base.getHost().equals(at.getHost()) && base.getPort() == at.getPort()").build();
    }

    private static MethodSpec keepsTheMethod() {
        return MethodSpec.methodBuilder("keepsTheMethod").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(boolean.class).addParameter(RedirectsType.RESPONSE, "response", Modifier.FINAL)
                .addStatement("return response.getStatusCode() == TEMPORARY_REDIRECT$W"
                        + "|| response.getStatusCode() == PERMANENT_REDIRECT")
                .build();
    }

    private static MethodSpec isRedirect() {
        return MethodSpec.methodBuilder("isRedirect").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(boolean.class).addParameter(RedirectsType.RESPONSE, "response", Modifier.FINAL)
                .addStatement("final int status = response.getStatusCode()")
                .addStatement("return status >= $T.HTTP_MULT_CHOICE && status < $T.HTTP_BAD_REQUEST$W"
                        + "&& response.getHeader($S) != null", HttpURLConnection.class, HttpURLConnection.class,
                        "Location")
                .build();
    }

    private static MethodSpec relative() {
        return MethodSpec.methodBuilder("relative").addModifiers(Modifier.PRIVATE).returns(String.class)
                .addParameter(URI.class, "at", Modifier.FINAL)
                .addStatement("final String path = SESSION_ID.matcher(at.getRawPath().substring($Z"
                        + "Math.min(at.getRawPath().length(), base.getRawPath().length() - 1))).replaceFirst($S)", "")
                .addStatement("return at.getRawQuery() == null ? path : path + $S + at.getRawQuery()", "?").build();
    }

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
}
