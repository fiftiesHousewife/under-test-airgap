package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import io.github.fiftieshousewife.airgap.standins.mail.KeptMail;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.Modifier;

// The generated MailedLogin's methods that read the code the application mailed from the tests' mail stand-ins (see
// KeptMail): how many messages they hold, and the newest code of the login's length once a message newer than the ask
// has come, waiting WAITS times WAIT_MILLIS for it
final class MailedCodeMethods {

    private MailedCodeMethods() {
    }

    static List<MethodSpec> all() {
        return Arrays.asList(mailed(), code(), newestOfLength(), pause());
    }

    static List<FieldSpec> constants() {
        return Arrays.asList(RedirectsType.constant(long.class, "WAIT_MILLIS", CodeBlock.of("100L")),
                RedirectsType.constant(int.class, "WAITS", CodeBlock.of("100")));
    }

    private static MethodSpec mailed() {
        return MethodSpec.methodBuilder("mailed").addModifiers(Modifier.PRIVATE, Modifier.STATIC).returns(int.class)
                .addStatement("return $T.running().stream().mapToInt($T::count).sum()", KeptMail.class,
                        KeptMail.class).build();
    }

    // The code of the login's length in the newest message, once one newer than the ask has come
    private static MethodSpec code() {
        return MethodSpec.methodBuilder("code").addModifiers(Modifier.PRIVATE).returns(String.class)
                .addParameter(int.class, "before", Modifier.FINAL)
                .addStatement("final int length = (($T) login.get($S)).intValue()", Number.class, "code_length")
                .beginControlFlow("for (int wait = 0; wait < WAITS; wait++)")
                .addStatement("final $T<String> code = mailed() > before ? newestOfLength(length) : $T.empty()",
                        Optional.class, Optional.class)
                .beginControlFlow("if (code.isPresent())").addStatement("return code.get()").endControlFlow()
                .addStatement("pause()").endControlFlow()
                .addStatement("throw new AssertionError($S$W+ length + $S)", "airgap: the application mailed no"
                        + " code of ", " characters after the login's request").build();
    }

    private static MethodSpec pause() {
        return MethodSpec.methodBuilder("pause").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .beginControlFlow("try").addStatement("$T.sleep(WAIT_MILLIS)", Thread.class)
                .nextControlFlow("catch ($T stopped)", InterruptedException.class)
                .addStatement("$T.currentThread().interrupt()", Thread.class)
                .addStatement("throw new $T($S,$Wstopped)", IllegalStateException.class,
                        "airgap: the login was stopped while it waited for the mailed code")
                .endControlFlow().build();
    }

    private static MethodSpec newestOfLength() {
        return MethodSpec.methodBuilder("newestOfLength").addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(ParameterizedTypeName.get(Optional.class, String.class))
                .addParameter(int.class, "length", Modifier.FINAL)
                .addStatement("return $T.running().stream().flatMap(each -> each.newestCodes().stream())"
                        + "$W.filter(each -> each.length() == length).findFirst()", KeptMail.class).build();
    }
}
