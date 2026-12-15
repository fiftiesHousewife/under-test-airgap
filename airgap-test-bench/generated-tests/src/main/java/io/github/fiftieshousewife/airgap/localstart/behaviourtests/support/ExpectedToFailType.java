package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;

import javax.lang.model.element.Modifier;

/**
 * The generated annotation that marks a test expected to fail, with why: a run counts the test aborted while it
 * fails, and fails it once it passes, so the fault's fix shows and the annotation comes off. It runs on every JUnit 5
 * and Java the generated tests support, as JUnit Pioneer's {@code @ExpectedToFail}, which needs Java 11, does not.
 */
public final class ExpectedToFailType {

    public static final String NAME = "ExpectedToFail";
    private static final String EXTENSION = "org.junit.jupiter.api.extension";

    private ExpectedToFailType() {
    }

    /**
     * @param annotation the annotation's own name, in the tests' shared package
     * @return the annotation, with the extension that runs it nested in it
     */
    public static TypeSpec of(final ClassName annotation) {
        final ClassName extension = annotation.nestedClass("Extension");
        return TypeSpec.annotationBuilder(NAME).addModifiers(Modifier.PUBLIC)
                .addAnnotation(AnnotationSpec.builder(Retention.class)
                        .addMember("value", "$T.RUNTIME", RetentionPolicy.class).build())
                .addAnnotation(AnnotationSpec.builder(Target.class)
                        .addMember("value", "$T.METHOD", ElementType.class).build())
                .addAnnotation(AnnotationSpec.builder(ClassName.get(EXTENSION, "ExtendWith"))
                        .addMember("value", "$T.class", extension).build())
                .addMethod(MethodSpec.methodBuilder("value").addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                        .returns(String.class).build())
                .addType(TypeSpec.classBuilder(extension.simpleName())
                        .addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                        .addSuperinterface(ClassName.get(EXTENSION, "InvocationInterceptor"))
                        .addMethod(intercept(annotation)).build())
                .build();
    }

    private static MethodSpec intercept(final ClassName annotation) {
        final ClassName interceptor = ClassName.get(EXTENSION, "InvocationInterceptor");
        final ClassName aborted = ClassName.get("org.opentest4j", "TestAbortedException");
        return interceptParameters(MethodSpec.methodBuilder("interceptTestMethod").addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC).addException(Throwable.class), interceptor)
                .addStatement("final String reason = method.getExecutable().getAnnotation($T.class).value()",
                        annotation)
                .beginControlFlow("try").addStatement("invocation.proceed()")
                .nextControlFlow("catch (final $T abortedAlready)", aborted).addStatement("throw abortedAlready")
                .nextControlFlow("catch (final Throwable failure)")
                .addStatement("throw new $T($S + reason, failure)", aborted, "Fails, as expected: ")
                .endControlFlow()
                .addStatement("throw new AssertionError($S + reason)", "Passes, so this fault is fixed: remove @"
                        + NAME + ". It was: ")
                .build();
    }

    private static MethodSpec.Builder interceptParameters(final MethodSpec.Builder method,
            final ClassName interceptor) {
        return method.addParameter(ParameterizedTypeName.get(interceptor.nestedClass("Invocation"),
                        TypeName.get(Void.class)), "invocation", Modifier.FINAL)
                .addParameter(ParameterizedTypeName.get(ClassName.get(EXTENSION, "ReflectiveInvocationContext"),
                        TypeName.get(Method.class)), "method", Modifier.FINAL)
                .addParameter(ClassName.get(EXTENSION, "ExtensionContext"), "context", Modifier.FINAL);
    }
}
