package io.github.fiftieshousewife.airgap.localstart.fortesting;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import javax.lang.model.element.Modifier;

// The generated ForTesting's arguments: the stand-ins read from the class path, each winning over an argument of the
// same name, and whether the agent guards the run.
final class ForTestingArguments {

    private static final String GATE = "io.github.fiftieshousewife.airgap.agent.Gate";

    private ForTestingArguments() {
    }

    static List<MethodSpec> methods(final ClassName self) {
        return Arrays.asList(withStandIns(), standIns(self), nameOf(), isGuarded());
    }

    private static MethodSpec withStandIns() {
        final ParameterizedTypeName strings = ParameterizedTypeName.get(List.class, String.class);
        return MethodSpec.methodBuilder("withStandIns").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(ForTestingSource.STRINGS).addParameter(ForTestingSource.STRINGS, "args", Modifier.FINAL)
                .addStatement("final $T standIns = standIns()", Properties.class)
                .addStatement("final $T all = new $T<>()", strings, ArrayList.class)
                .beginControlFlow("for (final String arg : args)")
                .beginControlFlow("if (!standIns.containsKey(nameOf(arg)))").addStatement("all.add(arg)")
                .endControlFlow().endControlFlow()
                .addStatement("standIns.stringPropertyNames().stream().sorted()\n.forEach(name -> all.add($S + name"
                        + " + $S + standIns.getProperty(name)))", "--", "=")
                .addStatement("return all.toArray(new String[0])").build();
    }

    private static MethodSpec standIns(final ClassName self) {
        return MethodSpec.methodBuilder("standIns").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(Properties.class)
                .addStatement("final $T standIns = new $T()", Properties.class, Properties.class)
                .beginControlFlow("try ($T in = $T.class.getResourceAsStream(STAND_INS))", InputStream.class, self)
                .beginControlFlow("if (in == null)")
                .addStatement("throw new $T($S + STAND_INS + $S)", IllegalStateException.class, "airgap: ",
                        " isn't on the test class path")
                .endControlFlow().addStatement("standIns.load(in)")
                .nextControlFlow("catch ($T unreadable)", IOException.class)
                .addStatement("throw new $T($S + STAND_INS + $S, unreadable)", IllegalStateException.class, "airgap: ",
                        " can't be read").endControlFlow()
                .addStatement("return standIns").build();
    }

    private static MethodSpec nameOf() {
        return MethodSpec.methodBuilder("nameOf").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "arg", Modifier.FINAL)
                .addStatement("final int equals = arg.indexOf('=')")
                .addStatement("return arg.startsWith($S) && equals > 0 ? arg.substring(2, equals) : $S", "--", "")
                .build();
    }

    private static MethodSpec isGuarded() {
        return MethodSpec.methodBuilder("isGuarded").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(boolean.class).beginControlFlow("try")
                .addStatement("$T.forName($S, false, null)", Class.class, GATE).addStatement("return true")
                .nextControlFlow("catch ($T absent)", ClassNotFoundException.class).addStatement("return false")
                .endControlFlow().build();
    }
}
