package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.RedirectsType;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.io.File;
import java.time.Clock;
import java.util.Collections;
import java.util.Map;
import java.util.regex.Pattern;
import javax.lang.model.element.Modifier;

// The generated class Given, which Requests, Setup and Ended use: what the explore settings hold, read when the tests
// run from the loop's settings file, so no password is written into a test. Its headers go with every request; its
// values fill each {given.<name>} in a request, and {today+n} becomes the date that many days from the day the test
// runs (see GivenFilling). airgap.value.<name> overrides a value, and airgap.localStartSettings the settings file,
// which must then be there. With no file at the default path there are no headers, so a test that needs none runs
// from any folder; a value neither holds fails the test saying so, rather than sending a request without it.
final class GivenType {

    static final String NAME = "Given";
    static final Pattern TOKEN = Pattern.compile("\\{(given\\.[^}]+|today(?:[+-]\\d+)?)}");
    static final TypeName TEXTS = ParameterizedTypeName.get(Map.class, String.class, String.class);
    private static final ClassName JSON_PATH = ClassName.get("io.restassured.path.json", "JsonPath");

    private GivenType() {
    }

    // settings: the loop's settings file, from the folder the tests run in
    static TypeSpec of(final String settings) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addField(RedirectsType.constant(String.class, "SETTINGS", CodeBlock.of("$S", settings)))
                .addField(RedirectsType.constant(Clock.class, "CLOCK", CodeBlock.of("$T.systemDefaultZone()",
                        Clock.class)))
                .addField(RedirectsType.constant(Pattern.class, "TOKEN", CodeBlock.of("$T.compile($S)", Pattern.class,
                        TOKEN.pattern())))
                .addField(FieldSpec.builder(JSON_PATH, "read", Modifier.PRIVATE, Modifier.STATIC).build())
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethod(headers()).addMethod(value()).addMethod(exploreSettings()).addMethod(settingsFile())
                .addMethods(GivenFilling.methods()).build();
    }

    private static MethodSpec headers() {
        return MethodSpec.methodBuilder("headers").addModifiers(Modifier.STATIC).returns(TEXTS)
                .addComment("The explore settings' headers, sent with every request")
                .addStatement("final $T settings = exploreSettings()", JSON_PATH)
                .addStatement("return settings.get($S) == null ? $T.emptyMap()$W: settings.getMap($S, String.class,"
                        + " String.class)", "explore.headers", Collections.class, "explore.headers").build();
    }

    private static MethodSpec value() {
        return MethodSpec.methodBuilder("value").addModifiers(Modifier.STATIC).returns(String.class)
                .addParameter(String.class, "name", Modifier.FINAL)
                .addStatement("final $T values = exploreSettings().getMap($S)",
                        ParameterizedTypeName.get(Map.class, String.class, Object.class), "explore.values")
                .addStatement("final Object value = values == null ? null : values.get(name)")
                .addStatement("final String given = $T.getProperty($S + name, value == null ? null :"
                        + " String.valueOf(value))", System.class, "airgap.value.")
                .beginControlFlow("if (given == null)")
                .addStatement("throw new $T($S$W+ name + $S$W+ name + $S + settingsFile().getAbsolutePath())",
                        IllegalStateException.class, "airgap: a request sends the explore settings' value of ",
                        ", but neither -Dairgap.value.", " nor the settings hold one: ")
                .endControlFlow().addStatement("return given").build();
    }

    private static MethodSpec exploreSettings() {
        return MethodSpec.methodBuilder("exploreSettings").addModifiers(Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.SYNCHRONIZED).returns(JSON_PATH)
                .beginControlFlow("if (read == null)")
                .addStatement("final $T file = settingsFile()", File.class)
                .addStatement("read = file.isFile() ? $T.from(file) : $T.from($S)", JSON_PATH, JSON_PATH, "{}")
                .endControlFlow().addStatement("return read").build();
    }

    private static MethodSpec settingsFile() {
        return MethodSpec.methodBuilder("settingsFile").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(File.class)
                .addStatement("final String named = $T.getProperty($S)", System.class, "airgap.localStartSettings")
                .addStatement("final $T file = new $T(named == null ? SETTINGS : named)", File.class, File.class)
                .beginControlFlow("if (named != null && !file.isFile())")
                .addStatement("throw new $T($S$W+ file.getAbsolutePath())", IllegalStateException.class,
                        "airgap: -Dairgap.localStartSettings names no file: ")
                .endControlFlow().addStatement("return file").build();
    }
}
