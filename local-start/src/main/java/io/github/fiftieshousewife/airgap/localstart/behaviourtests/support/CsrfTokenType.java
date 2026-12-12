package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.net.URI;
import java.util.regex.Pattern;
import javax.lang.model.element.Modifier;

/**
 * The generated class CsrfToken, a RestAssured filter on every request a test sends: a CSRF token the application
 * keeps in a cookie named XSRF-TOKEN goes back with each request as the header X-XSRF-TOKEN, as the explorer sends it,
 * for an application that checks the two match (Spring Security's CookieCsrfTokenRepository, Angular and Axios name
 * them so). Before the first request that changes something, while it holds no token, it reads the application's
 * address once, as a browser has the page before it posts a form, for the cookie.
 */
public final class CsrfTokenType {

    public static final String NAME = "CsrfToken";
    private static final String FILTER_PACKAGE = "io.restassured.filter";
    private static final String SPECIFICATION_PACKAGE = "io.restassured.specification";

    private CsrfTokenType() {
    }

    /** @return the filter, made with the application's address */
    public static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addSuperinterface(ClassName.get(FILTER_PACKAGE, "Filter"))
                .addField(RedirectsType.constant(String.class, "COOKIE", CodeBlock.of("$S", "XSRF-TOKEN")))
                .addField(RedirectsType.constant(String.class, "HEADER", CodeBlock.of("$S", "X-XSRF-TOKEN")))
                .addField(RedirectsType.constant(Pattern.class, "SAFE", CodeBlock.of("$T.compile($S)",
                        Pattern.class, "(?i)GET|HEAD|OPTIONS|TRACE")))
                .addField(URI.class, "base", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(String.class, "token", Modifier.PRIVATE).build())
                .addField(FieldSpec.builder(boolean.class, "looked", Modifier.PRIVATE).build())
                .addMethod(MethodSpec.constructorBuilder().addParameter(URI.class, "base", Modifier.FINAL)
                        .addStatement("this.base = base").build())
                .addMethod(filter()).addMethod(lookFirst()).addMethod(kept()).build();
    }

    private static MethodSpec filter() {
        return MethodSpec.methodBuilder("filter").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                .returns(RedirectsType.RESPONSE)
                .addParameter(ClassName.get(SPECIFICATION_PACKAGE, "FilterableRequestSpecification"), "request",
                        Modifier.FINAL)
                .addParameter(ClassName.get(SPECIFICATION_PACKAGE, "FilterableResponseSpecification"), "expected",
                        Modifier.FINAL)
                .addParameter(ClassName.get(FILTER_PACKAGE, "FilterContext"), "context", Modifier.FINAL)
                .addStatement("lookFirst(request.getMethod())")
                .beginControlFlow("if (token != null)")
                .addStatement("request.replaceHeader(HEADER, token)")
                .beginControlFlow("if (!request.getCookies().hasCookieWithName(COOKIE))")
                .addStatement("request.cookie(COOKIE, token)").endControlFlow()
                .endControlFlow()
                .addStatement("return kept(context.next(request, expected))").build();
    }

    // Reads the application's address once, for the cookie, before the first request that changes something
    private static MethodSpec lookFirst() {
        return MethodSpec.methodBuilder("lookFirst").addModifiers(Modifier.PRIVATE)
                .addParameter(String.class, "method", Modifier.FINAL)
                .beginControlFlow("if (token == null && !looked && !SAFE.matcher(method).matches())")
                .addStatement("looked = true")
                .addStatement("kept($T.given().redirects().follow(false).get(base))", RedirectsType.REST_ASSURED)
                .endControlFlow().build();
    }

    // The token a response sets, kept for the requests after it
    private static MethodSpec kept() {
        return MethodSpec.methodBuilder("kept").addModifiers(Modifier.PRIVATE).returns(RedirectsType.RESPONSE)
                .addParameter(RedirectsType.RESPONSE, "response", Modifier.FINAL)
                .addStatement("final String set = response.getCookie(COOKIE)")
                .beginControlFlow("if (set != null && !set.isEmpty())")
                .addStatement("token = set").endControlFlow()
                .addStatement("return response").build();
    }
}
