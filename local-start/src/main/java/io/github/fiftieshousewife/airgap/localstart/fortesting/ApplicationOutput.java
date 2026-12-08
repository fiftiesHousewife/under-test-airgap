package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import javax.lang.model.element.Modifier;

// The generated AirgapOutput, beside ForTesting: before the tests start the application, what it writes to the console
// goes to a file in the build's own folder, so each test's results hold only that test's output. An application that
// logs a stack trace for each request it rejects otherwise fills every test class's results with it, a whole run's
// worth filling the disk. The console names the file first; airgap.applicationOutput=console leaves the console as it
// is.
final class ApplicationOutput {

    static final String NAME = "AirgapOutput";
    static final String PROPERTY = "airgap.applicationOutput";
    static final String CONSOLE_TO_FILE = "consoleToFile";
    static final String FILE = "airgap/application-output.log";

    private ApplicationOutput() {
    }

    static String source(final String javaPackage) {
        return ForTestingSource.written(javaPackage, TypeSpec.classBuilder(NAME)
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addJavadoc("Where what the application writes to the console goes while the tests run.\n")
                .addField(FieldSpec.builder(String.class, "OUTPUT_PROPERTY", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("$S", PROPERTY).build())
                .addField(FieldSpec.builder(Object.class, "LOCK", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                        .initializer("new $T()", Object.class).build())
                .addField(boolean.class, "redirected", Modifier.PRIVATE, Modifier.STATIC)
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethod(consoleToFile()).addMethod(buildFolder()).addMethod(redirectTo()).build());
    }

    private static MethodSpec consoleToFile() {
        return MethodSpec.methodBuilder(CONSOLE_TO_FILE)
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addJavadoc("Unless the system property $L is {@code console}, sends what this JVM\nwrites to the"
                        + " console, the tests' own output included, to a file in the build's folder, as the\ntests do"
                        + " before they start the application, so each test's results hold only its own output.\nOnly"
                        + " the first call does it. The file is added to, never cleared, as test JVMs running side"
                        + "\nby side share it.\n", PROPERTY)
                .beginControlFlow("synchronized (LOCK)")
                .beginControlFlow("if (!redirected && !$S.equals($T.getProperty(OUTPUT_PROPERTY)))", "console",
                        System.class)
                .addStatement("redirectTo(new $T(buildFolder(), $S))", File.class, FILE)
                .addStatement("redirected = true").endControlFlow().endControlFlow().build();
    }

    // target with Maven, build with Gradle
    private static MethodSpec buildFolder() {
        return MethodSpec.methodBuilder("buildFolder").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class)
                .addStatement("return new $T($S).isFile() ? $S : $S", File.class, "pom.xml", "target", "build").build();
    }

    private static MethodSpec redirectTo() {
        return MethodSpec.methodBuilder("redirectTo").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .addParameter(File.class, "file", Modifier.FINAL)
                .beginControlFlow("try")
                .addStatement("$T.createDirectories(file.getAbsoluteFile().getParentFile().toPath())", Files.class)
                .addComment("Left open for the rest of the run: the application writes to it until the JVM ends")
                .addStatement("final $T output = new $T(new $T(file, true), true,$W$T.UTF_8.name())",
                        PrintStream.class, PrintStream.class, FileOutputStream.class, StandardCharsets.class)
                .addStatement("$T.setOut(output)", System.class).addStatement("$T.setErr(output)", System.class)
                .nextControlFlow("catch ($T unwritable)", IOException.class)
                .addStatement("throw new $T($S,$Wunwritable)", IllegalStateException.class,
                        "airgap: the file for the application's console output can't be written")
                .endControlFlow().build();
    }
}
