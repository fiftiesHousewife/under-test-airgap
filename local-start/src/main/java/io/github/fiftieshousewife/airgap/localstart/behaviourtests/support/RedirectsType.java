package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import javax.lang.model.element.Modifier;

/**
 * The generated class Redirects, a RestAssured filter on every request a test sends: it follows each redirect by hand,
 * as a browser does, so where the request ended is known, and puts that in the response's header {@link #ENDED_AT} for
 * the test to check. A 307 or 308 sends the request again, method, body and its own headers; any other a GET; one to
 * another host ends there, unsent. More than ten in a row fail the test.
 */
public final class RedirectsType {

    public static final String NAME = "Redirects";
    public static final String ENDED_AT = "Airgap-Ended-At";
    public static final ClassName REST_ASSURED = ClassName.get("io.restassured", "RestAssured");
    public static final ClassName RESPONSE = ClassName.get("io.restassured.response", "Response");
    public static final ClassName SPECIFICATION = ClassName.get("io.restassured.specification",
            "RequestSpecification");
    private static final String FILTER_PACKAGE = "io.restassured.filter";
    private static final ClassName HEADERS = ClassName.get("io.restassured.http", "Headers");
    private static final ClassName FILTERABLE = ClassName.get("io.restassured.specification",
            "FilterableRequestSpecification");

    private RedirectsType() {
    }

    /**
     * The filter that follows each redirect by hand.
     *
     * @return the filter, made with the specification it sends each redirect with and the application's address
     */
    public static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addSuperinterface(ClassName.get(FILTER_PACKAGE, "Filter"))
                .addFields(constants())
                .addField(SPECIFICATION, "followingNone", Modifier.PRIVATE, Modifier.FINAL)
                .addField(URI.class, "base", Modifier.PRIVATE, Modifier.FINAL)
                .addMethod(MethodSpec.constructorBuilder()
                        .addParameter(SPECIFICATION, "followingNone", Modifier.FINAL)
                        .addParameter(URI.class, "base", Modifier.FINAL)
                        .addStatement("this.followingNone = followingNone").addStatement("this.base = base").build())
                .addMethod(filter()).addMethod(stopsAfterTheMost()).addMethod(again())
                .addMethods(RedirectsWhere.methods()).build();
    }

    private static List<FieldSpec> constants() {
        return Arrays.asList(
                constant(int.class, "MOST_REDIRECTS", CodeBlock.of("10")),
                constant(int.class, "TEMPORARY_REDIRECT", CodeBlock.of("307")),
                constant(int.class, "PERMANENT_REDIRECT", CodeBlock.of("308")),
                constant(Pattern.class, "SESSION_ID", CodeBlock.of("$T.compile($S)", Pattern.class,
                        "(?i);jsessionid=[^/]*")),
                constant(Pattern.class, "NOT_SENT_AGAIN", CodeBlock.of("$T.compile($S)", Pattern.class,
                        "(?i)content-type|content-length|host|cookie")),
                constant(Pattern.class, "SLASHES", CodeBlock.of("$T.compile($S)", Pattern.class, "/{2,}")));
    }

    /**
     * A private constant of a generated class.
     *
     * @param value its initializer
     */
    public static FieldSpec constant(final Class<?> type, final String name, final CodeBlock value) {
        return FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL).initializer(value)
                .build();
    }

    /** @return a RestAssured filter's filter method, its request, expected and context named so, with no body yet */
    public static MethodSpec.Builder filterMethod() {
        return MethodSpec.methodBuilder("filter").addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
                .returns(RESPONSE).addParameter(FILTERABLE, "request", Modifier.FINAL)
                .addParameter(ClassName.get("io.restassured.specification", "FilterableResponseSpecification"),
                        "expected", Modifier.FINAL)
                .addParameter(ClassName.get(FILTER_PACKAGE, "FilterContext"), "context", Modifier.FINAL);
    }

    private static MethodSpec filter() {
        return filterMethod()
                .addStatement("$T response = context.next(request, expected)", RESPONSE)
                .addStatement("$T at = $T.create(request.getURI())", URI.class, URI.class)
                .beginControlFlow("for (int redirects = 0; isRedirect(response); redirects++)")
                .addStatement("at = at.resolve(response.getHeader($S))", "Location")
                .beginControlFlow("if (!isOnTheApplication(at))")
                .addStatement("return endedAt(response, at.toString())").endControlFlow()
                .addStatement("stopsAfterTheMost(redirects, at)")
                .addStatement("response = keepsTheMethod(response) ? again(request, at)$W"
                        + ": $T.given().spec(followingNone).get(at)", REST_ASSURED)
                .endControlFlow()
                .addStatement("return endedAt(response, relative(at))").build();
    }

    private static MethodSpec stopsAfterTheMost() {
        return MethodSpec.methodBuilder("stopsAfterTheMost").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .addParameter(int.class, "redirects", Modifier.FINAL).addParameter(URI.class, "at", Modifier.FINAL)
                .beginControlFlow("if (redirects == MOST_REDIRECTS)")
                .addStatement("throw new $T($S + MOST_REDIRECTS$W+ $S + at)", IllegalStateException.class,
                        "airgap: more than ", " redirects in a row, the last to ").endControlFlow().build();
    }

    // The request sent again, its method, body and own headers, to where it was redirected
    private static MethodSpec again() {
        return MethodSpec.methodBuilder("again").addModifiers(Modifier.PRIVATE).returns(RESPONSE)
                .addParameter(FILTERABLE, "request", Modifier.FINAL).addParameter(URI.class, "at", Modifier.FINAL)
                .addStatement("final $T sending = $T.given().spec(followingNone)", SPECIFICATION, REST_ASSURED)
                .addStatement("final $T kept = $T.query(followingNone).getHeaders()", HEADERS,
                        ClassName.get("io.restassured.specification", "SpecificationQuerier"))
                .addStatement("request.getHeaders().asList().stream()$Z.filter(each -> !kept.hasHeaderWithName("
                        + "each.getName())$W&& !NOT_SENT_AGAIN.matcher(each.getName()).matches())"
                        + "$Z.forEach(each -> sending.header(each.getName(), each.getValue()))")
                .addStatement("final String body = request.getBody()")
                .addStatement("return (body == null ? sending : sending.contentType(request.getContentType())"
                        + ".body(body))$Z.request(request.getMethod(), at)").build();
    }
}
