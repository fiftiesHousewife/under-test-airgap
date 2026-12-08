package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.lang.model.element.Modifier;

// The Java source of <Application>ForTesting: start(...) launches the Spring Boot application through its own main
// method (see StartedType) with each stand-in in airgap-for-testing.properties as a command-line argument, and with the
// arguments local start used when it is given none; main calls it; running() starts it once for the run. The
// arguments' handling is ForTestingArguments'.
final class ForTestingSource {

    static final String SUFFIX = "ForTesting";
    static final String STAND_INS = "airgap-for-testing.properties";
    static final ClassName CONTEXT = ClassName.get("org.springframework.context", "ConfigurableApplicationContext");
    static final ArrayTypeName STRINGS = ArrayTypeName.of(String.class);

    private ForTestingSource() {
    }

    // Each source by its path under the Java folder: the component, the Airgap types beside it, and AirgapChangelogs
    // only if it migrates
    static Map<String, String> files(final String mainClass, final List<String> arguments, final boolean migrates) {
        final String javaPackage = ClassName.bestGuess(mainClass).packageName();
        final String folder = javaPackage.isEmpty() ? "" : javaPackage.replace('.', '/') + "/";
        final Map<String, String> files = new LinkedHashMap<>();
        files.put(mainClass.replace('.', '/') + SUFFIX + ".java", of(mainClass, arguments, migrates));
        files.put(folder + RunningType.NAME + ".java", RunningType.source(javaPackage));
        files.put(folder + StartedType.NAME + ".java", StartedType.source(javaPackage));
        files.put(folder + ApplicationOutput.NAME + ".java", ApplicationOutput.source(javaPackage));
        if (migrates) {
            files.put(folder + ChangelogsSource.NAME + ".java", ChangelogsSource.of(javaPackage));
        }
        return files;
    }

    // migrates: whether a stand-in database has a changelog fixture for Liquibase to run before the application starts
    static String of(final String mainClass, final List<String> arguments, final boolean migrates) {
        final ClassName application = ClassName.bestGuess(mainClass);
        final String javaPackage = application.packageName();
        final ClassName self = self(application);
        final ClassName running = ClassName.get(javaPackage, RunningType.NAME);
        final TypeSpec type = TypeSpec.classBuilder(self).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc(javadoc(application))
                .addFields(fields(arguments))
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethods(runningMethods(running)).addMethod(main()).addMethod(start(application, migrates))
                .addMethod(StartedType.mainCalled(application))
                .addMethods(ForTestingArguments.methods(self)).build();
        return written(javaPackage, type);
    }

    // A source beside the application's main class, said to be written by local start
    static String written(final String javaPackage, final TypeSpec type) {
        return JavaFile.builder(javaPackage, type).indent("    ").skipJavaLangImports(true)
                .addFileComment("Written by airgap's local start, for the application's tests.").build().toString();
    }

    private static ClassName self(final ClassName application) {
        return ClassName.get(application.packageName(), application.simpleName() + SUFFIX);
    }

    private static List<FieldSpec> fields(final List<String> arguments) {
        return Arrays.asList(argumentsField(arguments),
                FieldSpec.builder(String.class, "STAND_INS", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                        .initializer("$S", "/" + STAND_INS).build(),
                FieldSpec.builder(Object.class, "LOCK", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                        .initializer("new $T()", Object.class).build(),
                FieldSpec.builder(CONTEXT, "context", Modifier.PRIVATE, Modifier.STATIC).build(),
                FieldSpec.builder(IllegalStateException.class, "failed", Modifier.PRIVATE, Modifier.STATIC).build());
    }

    private static FieldSpec argumentsField(final List<String> arguments) {
        return FieldSpec.builder(STRINGS, "ARGUMENTS", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("{$L}", CodeBlock.join(arguments.stream().map(each -> CodeBlock.of("$S", each))
                        .collect(Collectors.toList()), ",$W")).build();
    }

    private static CodeBlock javadoc(final ClassName application) {
        return CodeBlock.of("$L with each system it reaches stood in for, as airgap's local start found them. The"
                + " stand-ins are\nthe settings in $L, given to Spring as command-line arguments, so they win over"
                + " every\nsettings file and profile. Run by the build, the airgap agent guards it; run from an IDE,"
                + " add\n-javaagent:path/to/airgap-agent.jar to its run configuration to guard it too.\n\n<p>Tests call"
                + " {@code running().reset()} before each class: the application starts once for the run,\nand each"
                + " database standing in is put back to the rows it had once the application had started.\n",
                application.simpleName(), STAND_INS);
    }

    // A failed start is thrown again to every later class, never tried again: each leaves threads and caches behind,
    // and a run of them fills the heap. The application's console output goes to a file first (see ApplicationOutput)
    private static List<MethodSpec> runningMethods(final ClassName running) {
        return Arrays.asList(MethodSpec.methodBuilder("running").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .returns(running)
                .addJavadoc("Starts the application once for the run.\n\n"
                        + "@return the application, started on the first call and kept for the rest of the run\n")
                .beginControlFlow("synchronized (LOCK)")
                .beginControlFlow("if (context == null)")
                .addStatement("context = startedOnce()").addStatement("$T.keep(context)", running)
                .endControlFlow().addStatement("return new $T(context)", running).endControlFlow().build(),
                startedOnce(running.packageName()));
    }

    private static MethodSpec startedOnce(final String javaPackage) {
        return MethodSpec.methodBuilder("startedOnce").addModifiers(Modifier.PRIVATE, Modifier.STATIC).returns(CONTEXT)
                .beginControlFlow("if (failed != null)")
                .addStatement("throw new $T($S$W+ $S, failed)", IllegalStateException.class,
                        "airgap: the application failed to start", " for an earlier test class")
                .endControlFlow()
                .addStatement("$T.consoleToFile()", ClassName.get(javaPackage, ApplicationOutput.NAME))
                .beginControlFlow("try").addStatement("return start()")
                .nextControlFlow("catch ($T startFailed)", IllegalStateException.class)
                .addStatement("failed = startFailed").addStatement("throw startFailed")
                .endControlFlow().build();
    }

    private static MethodSpec main() {
        return MethodSpec.methodBuilder("main").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addJavadoc("Starts the application as {@link #start} does, from a run configuration or a command"
                        + " line.\n\n@param args the application's arguments; with none, those local start used\n")
                .addParameter(STRINGS, "args", Modifier.FINAL).addStatement("start(args)").build();
    }

    private static MethodSpec start(final ClassName application, final boolean migrates) {
        return MethodSpec.methodBuilder("start").addModifiers(Modifier.PUBLIC, Modifier.STATIC).returns(CONTEXT)
                .addJavadoc("Starts the application through its own main method, with a stand-in for each system.\n\n"
                        + "@param args the application's arguments; with none, those local start used\n"
                        + "@return the application's context, started\n")
                .addParameter(STRINGS, "args", Modifier.FINAL).varargs()
                .beginControlFlow("if (!isGuarded())")
                .addStatement("$T.getLog($T.class).warn($S$W+ $S$W+ $S)",
                        ClassName.get("org.apache.commons.logging", "LogFactory"), application,
                        "airgap: this run isn't guarded, so a system local start", " didn't stand in for would be"
                        + " reached:", " add -javaagent:path/to/airgap-agent.jar to guard it")
                .endControlFlow()
                .addCode(migrates ? CodeBlock.of("$T.migrated(standIns());\n",
                        ClassName.get(application.packageName(), ChangelogsSource.NAME)) : CodeBlock.of(""))
                .addCode(StartedType.starting(application.packageName()))
                .build();
    }
}
