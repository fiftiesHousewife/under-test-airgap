package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.MailedLoginType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.RedirectsType;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.lang.model.element.Modifier;

// The generated class Setup: the session each test class sends with, its cookies its own and each redirect followed
// by hand (see Redirects); the requests a class sends before its tests, the sign-in (see Setups), read from the fixture
// beside the tests by their place in the order the explorer sent them, each sent as the explorer sent it and taken; and
// the data a test met, loaded from the fixture beside its class. The fixture also holds each table's state at the
// explorer's start; the first class's session checks the tables against them, before any test, for StartingDataTest.
final class SetupType {

    static final String NAME = "Setup";
    static final String FIXTURE = "setup.json";
    static final ClassName JSON_PATH = ClassName.get("io.restassured.path.json", "JsonPath");
    static final TypeName REQUEST = ParameterizedTypeName.get(Map.class, String.class, Object.class);

    private SetupType() {
    }

    // forTesting: <Application>ForTesting, which starts the application once for the run and resets its databases
    // login: whether each test replays a login by a mailed code first (see MailedLoginType)
    static TypeSpec of(final ClassName self, final ClassName forTesting, final boolean login) {
        return TypeSpec.classBuilder(NAME).addModifiers(Modifier.FINAL)
                .addField(RedirectsType.constant(String.class, "FIXTURE", CodeBlock.of("$S", FIXTURE)))
                .addField(FieldSpec.builder(JSON_PATH, "SETUP", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                        .initializer("$T.from($T.requireNonNull($Z$T.class.getResource(FIXTURE),$WFIXTURE))",
                                JSON_PATH, Objects.class, self).build())
                .addField(fromFixture(ParameterizedTypeName.get(ClassName.get(List.class), REQUEST), "REQUESTS"))
                .addField(fromFixture(ParameterizedTypeName.get(List.class, String.class), "START"))
                .addField(FieldSpec.builder(Object.class, "CHECKING", Modifier.PRIVATE, Modifier.STATIC,
                        Modifier.FINAL).initializer("new Object()").build())
                .addField(ParameterizedTypeName.get(Map.class, String.class, String.class), "differences",
                        Modifier.PRIVATE, Modifier.STATIC)
                .addField(FieldSpec.builder(String[].class, "tablesWritten", Modifier.PRIVATE, Modifier.STATIC)
                        .initializer("new String[0]").build())
                .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                .addMethod(newSession(forTesting)).addMethod(startedAs()).addMethod(tables())
                .addMethod(differing(forTesting)).addMethods(rowsWritten(forTesting))
                .addMethod(tearDown(forTesting, login ? self.peerClass(MailedLoginType.NAME) : null))
                .addMethods(SetupSending.methods(self.peerClass(GivenType.NAME), forTesting, login)).build();
    }

    // A list the fixture holds, named in lower case
    private static FieldSpec fromFixture(final TypeName type, final String name) {
        return FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("SETUP.getList($S)", name.toLowerCase(Locale.ROOT)).build();
    }

    // The first class's session checks each table against its state at the explorer's start
    private static MethodSpec newSession(final ClassName forTesting) {
        return MethodSpec.methodBuilder("newSession").addModifiers(Modifier.STATIC)
                .returns(RedirectsType.SPECIFICATION)
                .beginControlFlow("synchronized (CHECKING)")
                .beginControlFlow("if (differences == null)")
                .addStatement("differences = new $T<>()", HashMap.class)
                .addStatement("final String[] started = START.toArray(new String[0])")
                .beginControlFlow("for (final String each : $T.running().differing(started))", forTesting)
                .addStatement("final int named = each.indexOf($S)", ": ")
                .addStatement("differences.put(each.substring(0, named), each.substring(named + 2))")
                .endControlFlow().endControlFlow().endControlFlow()
                .addStatement("return spec()").build();
    }

    // How each table differs from the state named, as the stand-in checks it; nothing for one that doesn't
    private static MethodSpec differing(final ClassName forTesting) {
        return MethodSpec.methodBuilder("differing").addModifiers(Modifier.STATIC).varargs().returns(String[].class)
                .addParameter(String[].class, "states", Modifier.FINAL)
                .addStatement("return $T.running().differing(states)", forTesting).build();
    }

    // Keeping the tables the test's request will write, as its fixture lists them, and the rows it changed in them
    private static List<MethodSpec> rowsWritten(final ClassName forTesting) {
        return Arrays.asList(MethodSpec.methodBuilder("keepRowsOfTablesWritten").addModifiers(Modifier.STATIC)
                        .beginControlFlow("if (tablesWritten.length > 0)")
                        .addStatement("$T.running().keepRowsOf(tablesWritten)", forTesting).endControlFlow().build(),
                MethodSpec.methodBuilder("rowsWritten").addModifiers(Modifier.STATIC).returns(String[][].class)
                        .addStatement("return $T.running().rowsWritten()", forTesting).build());
    }

    private static MethodSpec startedAs() {
        return MethodSpec.methodBuilder("startedAs").addModifiers(Modifier.STATIC)
                .returns(String.class).addParameter(String.class, "table", Modifier.FINAL)
                .beginControlFlow("synchronized (CHECKING)")
                .addStatement("return differences == null ? $S : differences.getOrDefault(table, $S)", "", "")
                .endControlFlow().build();
    }

    // Each table the fixture holds a start for, <database>/<table>
    private static MethodSpec tables() {
        return MethodSpec.methodBuilder("tables").addModifiers(Modifier.STATIC)
                .returns(ParameterizedTypeName.get(List.class, String.class))
                .addStatement("return START.stream().map(each -> each.substring(0, each.indexOf('@')))"
                        + "$Z.collect($T.toList())", Collectors.class).build();
    }

    // Resets the databases, which ends a login by a mailed code, so the next test logs in again; the login is forgotten
    // first, so a reset that fails doesn't leave the next tests sending a token it may have ended
    // mailedLogin: the generated MailedLogin, or null where there is none
    private static MethodSpec tearDown(final ClassName forTesting, final ClassName mailedLogin) {
        return MethodSpec.methodBuilder("tearDown").addModifiers(Modifier.STATIC)
                .addCode(mailedLogin == null ? CodeBlock.of("") : CodeBlock.builder()
                        .addStatement("$T.forget()", mailedLogin).build())
                .addStatement("$T.running().reset()", forTesting).build();
    }

    // The fixture: each request a test sends first, with its place in the run, method, address, content_type, body and
    // headers; and each table's state at the explorer's start
    static String fixtureOf(final Setups setups, final List<String> start) {
        final List<Map<String, Object>> requests = new ArrayList<>();
        for (final int at : setups.places()) {
            final Map<?, ?> each = setups.at(at);
            final Map<String, Object> request = new LinkedHashMap<>();
            request.put("at", at);
            request.put("method", RecordedRequest.methodOf(each));
            request.putAll(RecordedRequest.of(each));
            requests.add(request);
        }
        final Map<String, Object> fixture = new LinkedHashMap<>();
        fixture.put("requests", requests);
        fixture.put("start", start);
        setups.login().ifPresent(login -> fixture.put("login", login));
        return JsonWriting.of(fixture) + "\n";
    }
}
