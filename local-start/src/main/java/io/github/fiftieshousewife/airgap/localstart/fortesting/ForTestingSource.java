package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.lang.model.element.Modifier;

// The Java source of <Application>ForTesting: start(...) launches the Spring Boot application with each stand-in in
// airgap-for-testing.properties as a command-line argument, and with the arguments local start used when it is given
// none; main calls it; running() starts it once for the run. The arguments' handling is ForTestingArguments'.
final class ForTestingSource {

    static final String SUFFIX = "ForTesting";
    static final String STAND_INS = "airgap-for-testing.properties";
    static final ClassName CONTEXT = ClassName.get("org.springframework.context", "ConfigurableApplicationContext");
    static final ArrayTypeName STRINGS = ArrayTypeName.of(String.class);

    private ForTestingSource() {
    }

    // Each source by its path under the Java folder: the component, and AirgapChangelogs beside it if it migrates
    static Map<String, String> files(final String mainClass, final List<String> arguments, final boolean migrates) {
        final Map<String, String> files = new TreeMap<>();
        files.put(mainClass.replace('.', '/') + SUFFIX + ".java", of(mainClass, arguments, migrates));
        if (migrates) {
            final int dot = mainClass.lastIndexOf('.');
            final String javaPackage = dot < 0 ? "" : mainClass.substring(0, dot);
            files.put(javaPackage.replace('.', '/') + (dot < 0 ? "" : "/") + ChangelogsSource.NAME + ".java",
                    ChangelogsSource.of(javaPackage));
        }
        return files;
    }

    // migrates: whether a stand-in database has a changelog fixture for Liquibase to run before the application starts
    static String of(final String mainClass, final List<String> arguments, final boolean migrates) {
        final int dot = mainClass.lastIndexOf('.');
        final String javaPackage = dot < 0 ? "" : mainClass.substring(0, dot);
        final ClassName application = ClassName.get(javaPackage, mainClass.substring(dot + 1));
        final ClassName self = ClassName.get(javaPackage, application.simpleName() + SUFFIX);
        final ClassName running = self.nestedClass(RunningType.NAME);
        final TypeSpec type = TypeSpec.classBuilder(self).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc(javadoc(application))
                .addFields(fields(arguments))
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethod(runningMethod(running)).addMethod(main()).addMethod(start(application, migrates))
                .addMethods(ForTestingArguments.methods(self))
                .addType(RunningType.of()).build();
        return JavaFile.builder(javaPackage, type).indent("    ").skipJavaLangImports(true).build().toString();
    }

    private static List<FieldSpec> fields(final List<String> arguments) {
        return Arrays.asList(argumentsField(arguments),
                FieldSpec.builder(String.class, "STAND_INS", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                        .initializer("$S", "/" + STAND_INS).build(),
                FieldSpec.builder(Object.class, "LOCK", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                        .initializer("new $T()", Object.class).build(),
                FieldSpec.builder(CONTEXT, "context", Modifier.PRIVATE, Modifier.STATIC).build());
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

    private static MethodSpec runningMethod(final ClassName running) {
        return MethodSpec.methodBuilder("running").addModifiers(Modifier.PUBLIC, Modifier.STATIC).returns(running)
                .addJavadoc("@return the application, started on the first call and kept for the rest of the run\n")
                .beginControlFlow("synchronized (LOCK)")
                .beginControlFlow("if (context == null)").addStatement("context = start()")
                .addStatement("$T.keep(context)", running)
                .endControlFlow().addStatement("return new $T(context)", running).endControlFlow().build();
    }

    private static MethodSpec main() {
        return MethodSpec.methodBuilder("main").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addParameter(STRINGS, "args", Modifier.FINAL).addStatement("start(args)").build();
    }

    private static MethodSpec start(final ClassName application, final boolean migrates) {
        return MethodSpec.methodBuilder("start").addModifiers(Modifier.PUBLIC, Modifier.STATIC).returns(CONTEXT)
                .addParameter(STRINGS, "args", Modifier.FINAL).varargs()
                .beginControlFlow("if (!isGuarded())")
                .addStatement("$T.getLog($T.class).warn($S$W+ $S$W+ $S)",
                        ClassName.get("org.apache.commons.logging", "LogFactory"), application,
                        "airgap: this run isn't guarded, so a system local start", " didn't stand in for would be"
                        + " reached:", " add -javaagent:path/to/airgap-agent.jar to guard it")
                .endControlFlow()
                .addCode(migrates ? CodeBlock.of("$T.migrated(standIns());\n",
                        ClassName.get(application.packageName(), ChangelogsSource.NAME)) : CodeBlock.of(""))
                .addStatement("return $T.run($T.class, withStandIns(args.length == 0 ? ARGUMENTS : args))",
                        ClassName.get("org.springframework.boot", "SpringApplication"), application)
                .build();
    }
}
