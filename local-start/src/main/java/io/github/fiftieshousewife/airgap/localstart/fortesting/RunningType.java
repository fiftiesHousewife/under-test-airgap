package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import javax.lang.model.element.Modifier;

// The generated ForTesting.Running: the started application, its address, and its reset, which asks the stand-in
// databases' own copies to put each back as it was once the application had started. The copies are the stand-in
// driver's, in the agent or the stand-ins jar, found by name so the component needs neither to compile.
final class RunningType {

    static final String NAME = "Running";
    private static final String STARTED_COPIES = "io.github.fiftieshousewife.airgap.dialects.jdbc.StartedCopies";

    private RunningType() {
    }

    static TypeSpec of() {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                .addJavadoc("The started application, and each of its stand-in databases as it was once started.\n")
                .addField(ForTestingSource.CONTEXT, "context", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(String.class, "STARTED_COPIES", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("$S", STARTED_COPIES).build())
                .addMethod(MethodSpec.constructorBuilder()
                        .addParameter(ForTestingSource.CONTEXT, "context", Modifier.FINAL)
                        .addStatement("this.context = context").build())
                .addMethod(MethodSpec.methodBuilder("keep").addModifiers(Modifier.STATIC)
                        .addParameter(ForTestingSource.CONTEXT, "context", Modifier.FINAL)
                        .addComment("Once started: closed when the run ends, and each stand-in database kept")
                        .addStatement("$T.getRuntime().addShutdownHook(new $T(context::close))", Runtime.class,
                                Thread.class)
                        .addStatement("copies($S)", "keepEach").build())
                .addMethod(address()).addMethod(reset()).addMethod(copies()).build();
    }

    private static MethodSpec address() {
        return MethodSpec.methodBuilder("address").addModifiers(Modifier.PUBLIC).returns(String.class)
                .addJavadoc("@return the address the application answers at, such as http://localhost:51234/shop\n")
                .addStatement("final $T settings = context.getEnvironment()",
                        ClassName.get("org.springframework.core.env", "Environment"))
                .addStatement("final String scheme = $S.equals(settings.getProperty($S)) ? $S : $S", "true",
                        "server.ssl.enabled", "https", "http")
                .addStatement("return scheme + $S + settings.getProperty($S)\n+ settings.getProperty($S, $S)",
                        "://localhost:", "local.server.port", "server.servlet.context-path", "")
                .build();
    }

    private static MethodSpec reset() {
        return MethodSpec.methodBuilder("reset").addModifiers(Modifier.PUBLIC).returns(String.class)
                .addJavadoc("@return the address, once each stand-in database is back to the rows it had when the"
                        + " application had started\n")
                .addStatement("copies($S)", "restoreEach").addStatement("return address()").build();
    }

    // With no stand-in database, there is nothing to keep or restore
    private static MethodSpec copies() {
        return MethodSpec.methodBuilder("copies").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .addParameter(String.class, "step", Modifier.FINAL)
                .beginControlFlow("try")
                .addStatement("$T.forName(STARTED_COPIES).getMethod(step).invoke(null)", Class.class)
                .nextControlFlow("catch ($T absent)", ClassNotFoundException.class)
                .addStatement("return")
                .nextControlFlow("catch ($T failed)", ReflectiveOperationException.class)
                .addStatement("throw new $T($S + step + $S, failed)", IllegalStateException.class,
                        "airgap: the stand-in databases' ", " failed")
                .endControlFlow().build();
    }
}
