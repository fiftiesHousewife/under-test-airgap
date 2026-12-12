package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.util.Arrays;
import javax.lang.model.element.Modifier;

// The generated AirgapRunning, beside ForTesting: the started application, its address, its reset, which asks the
// stand-in databases' own copies to put each back as it was once the application had started, and the loading of a
// test's data. The copies and the loading are the stand-in driver's, in the agent or the stand-ins jar, found by name
// so the component needs neither to compile.
final class RunningType {

    static final String NAME = "AirgapRunning";
    private static final String STARTED_COPIES = "io.github.fiftieshousewife.airgap.dialects.jdbc.StartedCopies";
    private static final String TABLE_DATA = "io.github.fiftieshousewife.airgap.dialects.jdbc.TestData";

    private RunningType() {
    }

    static String source(final String javaPackage) {
        return ForTestingSource.written(javaPackage, of(ClassName.get(javaPackage, NAME)));
    }

    private static TypeSpec of(final ClassName running) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addField(ForTestingSource.CONTEXT, "context", Modifier.PRIVATE, Modifier.FINAL)
                .addField(FieldSpec.builder(String.class, "STARTED_COPIES", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("$S", STARTED_COPIES).build())
                .addField(FieldSpec.builder(String.class, "TABLE_DATA", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("$S", TABLE_DATA).build())
                .addMethod(MethodSpec.constructorBuilder()
                        .addParameter(ForTestingSource.CONTEXT, "context", Modifier.FINAL)
                        .addStatement("this.context = context").build())
                .addMethod(MethodSpec.methodBuilder("keep").addModifiers(Modifier.STATIC)
                        .addParameter(ForTestingSource.CONTEXT, "context", Modifier.FINAL)
                        .addComment("Once started: closed when the run ends, and each stand-in database kept")
                        .addStatement("$T.getRuntime().addShutdownHook(new $T(context::close))", Runtime.class,
                                Thread.class)
                        .addStatement("standIn(STARTED_COPIES, $S)", "keepEach").build())
                .addMethod(address()).addMethod(reset(running)).addMethod(load(running)).addMethod(differing())
                .addMethod(keepRowsOf()).addMethod(rowsWritten())
                .addMethod(standIn()).build();
    }

    private static MethodSpec address() {
        return MethodSpec.methodBuilder("address").addModifiers(Modifier.PUBLIC).returns(String.class)
                .addStatement("final $T settings = context.getEnvironment()",
                        ClassName.get("org.springframework.core.env", "Environment"))
                .addStatement("final String scheme = $S.equals(settings.getProperty($S)) ? $S : $S", "true",
                        "server.ssl.enabled", "https", "http")
                .addStatement("return scheme + $S + settings.getProperty($S)", "://localhost:", "local.server.port")
                .build();
    }

    private static MethodSpec reset(final ClassName running) {
        return MethodSpec.methodBuilder("reset").addModifiers(Modifier.PUBLIC).returns(running)
                .addStatement("standIn(STARTED_COPIES, $S)", "restoreEach").addStatement("return this").build();
    }

    private static MethodSpec load(final ClassName running) {
        return MethodSpec.methodBuilder("load").addModifiers(Modifier.PUBLIC).returns(running).varargs()
                .addParameter(String[].class, "data", Modifier.FINAL)
                .addStatement("standIn(TABLE_DATA, $S, (Object) data)", "load").addStatement("return this").build();
    }

    private static MethodSpec differing() {
        return MethodSpec.methodBuilder("differing").addModifiers(Modifier.PUBLIC).returns(String[].class).varargs()
                .addParameter(String[].class, "data", Modifier.FINAL)
                .addStatement("final Object differing = standIn(TABLE_DATA, $S, (Object) data)", "differing")
                .addStatement("return differing == null ? new String[0] : (String[]) differing").build();
    }

    private static MethodSpec keepRowsOf() {
        return MethodSpec.methodBuilder("keepRowsOf").addModifiers(Modifier.PUBLIC).varargs()
                .addParameter(String[].class, "tables", Modifier.FINAL)
                .addStatement("standIn(TABLE_DATA, $S, (Object) tables)", "keepRowsOf").build();
    }

    // Each row the request wrote in the tables kept, as the stand-in reads it; none without a stand-in database
    private static MethodSpec rowsWritten() {
        return MethodSpec.methodBuilder("rowsWritten").addModifiers(Modifier.PUBLIC).returns(String[][].class)
                .addStatement("final Object written = standIn(TABLE_DATA, $S)", "rowsWritten")
                .addStatement("return written == null ? new String[0][] : (String[][]) written").build();
    }

    // With no stand-in database, there is nothing to keep, restore, load or check
    private static MethodSpec standIn() {
        return MethodSpec.methodBuilder("standIn").addModifiers(Modifier.PRIVATE, Modifier.STATIC).varargs()
                .returns(Object.class)
                .addParameter(String.class, "type", Modifier.FINAL).addParameter(String.class, "step", Modifier.FINAL)
                .addParameter(Object[].class, "arguments", Modifier.FINAL)
                .beginControlFlow("try")
                .addStatement("final $T<?>[] types = $T.stream(arguments).map($T::getClass).toArray($T[]::new)",
                        Class.class, Arrays.class, Object.class, Class.class)
                .addStatement("return $T.forName(type).getMethod(step, types).invoke(null, arguments)", Class.class)
                .nextControlFlow("catch ($T absent)", ClassNotFoundException.class)
                .addComment("No stand-in database: an application that reaches one has airgap's driver, or the agent,")
                .addComment("and with it these copies, on its class path")
                .addStatement("return null")
                .nextControlFlow("catch ($T failed)", ReflectiveOperationException.class)
                .addStatement("throw new $T($S + step + $S, failed)", IllegalStateException.class,
                        "airgap: the stand-in databases' ", " failed")
                .endControlFlow().build();
    }
}
