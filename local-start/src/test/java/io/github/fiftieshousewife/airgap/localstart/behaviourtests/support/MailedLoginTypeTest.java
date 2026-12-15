package io.github.fiftieshousewife.airgap.localstart.behaviourtests.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.standins.mail.KeptMail;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.filter.Filter;
import io.restassured.specification.RequestSpecification;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Modifier;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The generated MailedLogin, compiled and put before a test's requests: it asks for the code, reads it from the mail
// stand-in, sends it back and sends the token in the header listed; it logs in once until forgotten, as a test's reset
// ends the login, and again on the next request after
@Tag("no-sandbox")
@SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "UNENCRYPTED_SERVER_SOCKET"},
        justification = "Compiling and loading the generated source throws what the compiler and reflection throw;"
                + " a socket opened and closed at once, for a free port of this machine")
class MailedLoginTypeTest {

    private static final String PACKAGE = "org.example.behaviours";
    private static final Map<String, Object> LOGIN = Map.of(
            "asked", Map.of("method", "POST", "address", "/ask", "content_type", "", "body", ""),
            "validated", Map.of("method", "POST", "address", "/validate?token={code}", "content_type", "",
                    "body", ""),
            "code_length", 5, "headers", List.of("X-Token"), "token", "access.token");

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    // MailedLogin and a public class beside it that makes one and forgets the login, compiled into the folder
    private static Class<?> compiled(final Path folder) throws Exception {
        final ClassName filter = ClassName.get(PACKAGE, MailedLoginType.NAME);
        final TypeSpec logins = TypeSpec.classBuilder("Logins").addModifiers(Modifier.PUBLIC)
                .addMethod(MethodSpec.methodBuilder("of").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                        .returns(Filter.class).addParameter(RequestSpecification.class, "plain")
                        .addParameter(ParameterizedTypeName.get(Map.class, String.class, Object.class), "login")
                        .addStatement("return $T.of(plain, login)", filter).build())
                .addMethod(MethodSpec.methodBuilder("newCode").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                        .returns(String.class).addStatement("return $T.newCode()", filter).build())
                .addMethod(MethodSpec.methodBuilder("forget").addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                        .addStatement("$T.forget()", filter).build()).build();
        final List<String> arguments = new ArrayList<>(List.of("-cp", System.getProperty("java.class.path"), "-d",
                folder.toString()));
        for (final TypeSpec type : List.of(MailedLoginType.of(), logins)) {
            arguments.add(JavaFile.builder(PACKAGE, type).build().writeToPath(folder.resolve("sources")).toString());
        }
        ToolProvider.getSystemJavaCompiler().run(null, null, null, arguments.toArray(new String[0]));
        return new URLClassLoader(new URL[] {folder.toUri().toURL()}, MailedLoginTypeTest.class.getClassLoader())
                .loadClass(PACKAGE + ".Logins");
    }

    private static int status(final RequestSpecification plain, final Filter login) {
        return RestAssured.given().spec(plain).filter(login).get("/protected").getStatusCode();
    }

    @Test
    void logsInByTheMailedCodeBeforeTheFirstRequestAndAgainOnceForgotten(@TempDir final Path folder)
            throws Exception {
        final Class<?> logins = compiled(folder);
        final int mailPort = freePort();
        try (KeptMail mail = KeptMail.on(mailPort);
             CodeMailingApplication application = new CodeMailingApplication(mailPort)) {
            final RequestSpecification plain = new RequestSpecBuilder().setBaseUri(application.address()).build();
            final Filter login = (Filter) logins.getMethod("of", RequestSpecification.class, Map.class)
                    .invoke(null, plain, LOGIN);
            final List<Integer> statuses = new ArrayList<>(List.of(status(plain, login), status(plain, login)));
            final int asksBeforeForgetting = application.asks();
            logins.getMethod("forget").invoke(null);
            statuses.add(status(plain, login));
            assertAll(
                    () -> assertThat(statuses).containsExactly(200, 200, 200),
                    () -> assertThat(asksBeforeForgetting).isEqualTo(1),
                    () -> assertThat(application.asks()).isEqualTo(2),
                    () -> assertThat(mail.count()).isEqualTo(2));
        }
    }

    // A test of the login's own request that sends the code back gets a code asked for once the test has logged in
    @Test
    void givesANewCodeAskedForOnceLoggedIn(@TempDir final Path folder) throws Exception {
        final Class<?> logins = compiled(folder);
        final int mailPort = freePort();
        try (KeptMail mail = KeptMail.on(mailPort);
             CodeMailingApplication application = new CodeMailingApplication(mailPort)) {
            logins.getMethod("of", RequestSpecification.class, Map.class).invoke(null,
                    new RequestSpecBuilder().setBaseUri(application.address()).build(), LOGIN);
            logins.getMethod("forget").invoke(null);
            final Object code = logins.getMethod("newCode").invoke(null);
            assertAll(
                    () -> assertThat(mail.count()).isEqualTo(2),
                    () -> assertThat(code).isEqualTo(application.newestCode()));
        }
    }
}
