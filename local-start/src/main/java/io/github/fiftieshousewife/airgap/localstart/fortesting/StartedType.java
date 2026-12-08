package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import java.io.File;
import java.io.IOException;
import javax.lang.model.element.Modifier;

// The generated AirgapStarted, beside ForTesting, and how start() uses it: the application is started by its own main
// method, as local start started it, since a main often builds the application itself (adding configuration classes
// with SpringApplicationBuilder, setting a banner or a profile), and the main class alone may start an empty context.
// AirgapStarted is an initializer, which Spring Boot calls on the thread that starts each application, before its
// context is refreshed; it keeps the last, since a Spring Cloud bootstrap context is started before the application's
// own. Not a listener for ApplicationReadyEvent: an application may deliver its events on threads of its own, after
// main has returned. Once main returns, the context must be active. Spring Boot finds the initializer in
// META-INF/spring.factories, which every version from 1 to 4 reads; context.initializer.classes is gone from 4.
final class StartedType {

    static final String NAME = "AirgapStarted";
    static final String FACTORIES = "META-INF/spring.factories";
    private static final ClassName INITIALIZER = ClassName.get("org.springframework.context",
            "ApplicationContextInitializer");

    private StartedType() {
    }

    static String source(final String javaPackage) {
        return ForTestingSource.written(javaPackage, of());
    }

    private static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addSuperinterface(ParameterizedTypeName.get(INITIALIZER, ForTestingSource.CONTEXT))
                .addJavadoc("Keeps the context of the last application started: the one the main method starts.\n"
                        + "Spring Boot makes an instance for each application, so the context is kept in a static\n"
                        + "field, for the tests to read once main has returned.\n")
                .addField(FieldSpec.builder(ForTestingSource.CONTEXT, "context", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.VOLATILE).build())
                .addMethod(MethodSpec.methodBuilder("initialize").addAnnotation(Override.class)
                        .addModifiers(Modifier.PUBLIC).addParameter(ForTestingSource.CONTEXT, "starting",
                                Modifier.FINAL)
                        .addStatement("keep(starting)").build())
                .addMethod(MethodSpec.methodBuilder("keep").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                        .addParameter(ForTestingSource.CONTEXT, "starting", Modifier.FINAL)
                        .addStatement("context = starting").build())
                .addMethod(started())
                .build();
    }

    // The context of the last application started, once main has returned; an error if none is running
    private static MethodSpec started() {
        return MethodSpec.methodBuilder("started").addModifiers(Modifier.STATIC).returns(ForTestingSource.CONTEXT)
                .addStatement("final $T last = context", ForTestingSource.CONTEXT)
                .beginControlFlow("if (last == null)")
                .addStatement("throw new $T($S$W+ $S$W+ $S)", IllegalStateException.class,
                        "airgap: the application's main method ended with no application started:",
                        " is " + FACTORIES + " on the test class path?",
                        " It names the initializer that keeps the context")
                .endControlFlow()
                .beginControlFlow("if (!last.isActive())")
                .addStatement("throw new $T($S$W+ $S)", IllegalStateException.class,
                        "airgap: the application started, then stopped",
                        " before its main method ended: its log, above, says why")
                .endControlFlow()
                .addStatement("return last").build();
    }

    // The spring.factories that names AirgapStarted as an initializer, for the test resources
    static String naming(final String javaPackage) {
        return "# Written by airgap's local start: keeps the application's context for its tests\n"
                + INITIALIZER.canonicalName() + "=" + ClassName.get(javaPackage, NAME).reflectionName() + "\n";
    }

    // A console row for spring.factories, written into the test resources' folder
    static String writtenInto(final File resources, final String main) throws IOException {
        return IntoProject.write(new File(resources, FACTORIES), naming(ClassName.bestGuess(main).packageName()));
    }

    // The statements that start the application through its main method and return the context it started
    static CodeBlock starting(final String javaPackage) {
        final ClassName started = ClassName.get(javaPackage, NAME);
        return CodeBlock.builder()
                .addStatement("mainCalled(withStandIns(args.length == 0 ? ARGUMENTS : args))")
                .addStatement("return $T.started()", started).build();
    }

    // The application's main method, called with the arguments, any exception it throws wrapped to say so
    static MethodSpec mainCalled(final ClassName application) {
        return MethodSpec.methodBuilder("mainCalled").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .addParameter(String[].class, "arguments", Modifier.FINAL)
                .beginControlFlow("try").addStatement("$T.main(arguments)", application)
                .nextControlFlow("catch ($T failed)", Exception.class)
                .addStatement("throw new $T($S, failed)", IllegalStateException.class,
                        "airgap: the application's main method failed")
                .endControlFlow().build();
    }
}
