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
    private static final String TABLE_DATA = "io.github.fiftieshousewife.airgap.dialects.jdbc.TableData";

    private RunningType() {
    }

    static String source(final String javaPackage) {
        return ForTestingSource.written(javaPackage, of(ClassName.get(javaPackage, NAME)));
    }

    private static TypeSpec of(final ClassName running) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc("The started application, and each of its stand-in databases as it was once started.\n")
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
                .addMethod(standIn()).build();
    }

    private static MethodSpec address() {
        return MethodSpec.methodBuilder("address").addModifiers(Modifier.PUBLIC).returns(String.class)
                .addJavadoc("Where the application's server is: each request a test sends names its whole path, its\n"
                        + "context path too, as the explorer sent it.\n\n"
                        + "@return the server's address, such as http://localhost:51234\n")
                .addStatement("final $T settings = context.getEnvironment()",
                        ClassName.get("org.springframework.core.env", "Environment"))
                .addStatement("final String scheme = $S.equals(settings.getProperty($S)) ? $S : $S", "true",
                        "server.ssl.enabled", "https", "http")
                .addStatement("return scheme + $S + settings.getProperty($S)", "://localhost:", "local.server.port")
                .build();
    }

    private static MethodSpec reset(final ClassName running) {
        return MethodSpec.methodBuilder("reset").addModifiers(Modifier.PUBLIC).returns(running)
                .addJavadoc("Puts each stand-in database back as it was once the application had started.\n\n"
                        + "@return this application, its databases reset\n")
                .addStatement("standIn(STARTED_COPIES, $S)", "restoreEach").addStatement("return this").build();
    }

    private static MethodSpec load(final ClassName running) {
        return MethodSpec.methodBuilder("load").addModifiers(Modifier.PUBLIC).returns(running).varargs()
                .addParameter(String[].class, "data", Modifier.FINAL)
                .addJavadoc("Loads each table's data in place of its rows, from the files under {@code airgap/data}"
                        + " on the\nclass path.\n\n"
                        + "@param data each as {@code <database>/<table>@<ranges>}, the numbers of the versions of its"
                        + " rows\n"
                        + "@return this application, the data loaded\n")
                .addStatement("standIn(TABLE_DATA, $S, (Object) data)", "load").addStatement("return this").build();
    }

    private static MethodSpec differing() {
        return MethodSpec.methodBuilder("differing").addModifiers(Modifier.PUBLIC).returns(String[].class).varargs()
                .addParameter(String[].class, "data", Modifier.FINAL)
                .addJavadoc("Checks each table's rows against a state the explorer met.\n\n"
                        + "@param data each as {@link #load} takes it\n"
                        + "@return for each table whose rows differ, {@code <database>/<table>: } and how\n")
                .addStatement("final Object differing = standIn(TABLE_DATA, $S, (Object) data)", "differing")
                .addStatement("return differing == null ? new String[0] : (String[]) differing").build();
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
