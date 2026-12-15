package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.BaseClassType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.CsrfTokenType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.ExpectedRowType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.ExpectedToFailType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.JsonType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.MailedLoginType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.RedirectsType;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.support.WrittenRowType;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.element.Modifier;

// The classes the tests share, by name, in the application's behaviours package (see TestClass#packageOf): the base
// class every test class extends, the session's Setup, its Redirects filter and the Given values; Json, which writes
// a JSON body; and SetupRequests, a constant for each request a class sends first, by its place in the explorer's run
final class SupportFiles {

    static final String SETUP_REQUESTS = "SetupRequests";
    private static final String WRITTEN_BY = "Written by airgap's local start. ";

    private SupportFiles() {
    }

    // settings: the loop's settings file, from the folder the tests run in
    static Map<String, String> of(final String main, final String settings, final Setups setups) {
        final String tests = TestClass.packageOf(main);
        final ClassName setup = ClassName.get(tests, SetupType.NAME);
        final Map<String, String> files = new LinkedHashMap<>();
        files.put(BaseClassType.NAME, written(main, BaseClassType.of(setup, setups.login().isPresent()),
                "What every test class shares."));
        files.put(SetupType.NAME, written(main, SetupType.of(setup, TestClass.forTesting(main),
                setups.login().isPresent()), "Each test class's session, and the data each test met."));
        files.putAll(rows(main, tests));
        files.putAll(filters(main, setups.login().isPresent()));
        files.put(GivenType.NAME, written(main, GivenType.of(settings), "What the explore settings hold, read when"
                + " the tests run, and the\nrequests' values made from them and from the day."));
        files.put(JsonType.NAME, written(main, JsonType.of(ClassName.get(tests, JsonType.NAME)),
                "Writes a JSON body field by field."));
        files.put(ExpectedToFailType.NAME, written(main, ExpectedToFailType.of(ClassName.get(tests,
                ExpectedToFailType.NAME)), "Marks a test expected to fail, with why."));
        files.put(SETUP_REQUESTS, written(main, setupRequests(setups.names()), "The requests a test class sends"
                + " first, by their place in the\nexplorer's run."));
        return files;
    }

    // The rows a test's request changed, and the matcher of each a test expects
    private static Map<String, String> rows(final String main, final String tests) {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put(WrittenRowType.NAME, written(main, WrittenRowType.of(ClassName.get(tests, WrittenRowType.NAME)),
                "A row a test's request changed."));
        files.put(ExpectedRowType.NAME, written(main, ExpectedRowType.of(ClassName.get(tests,
                ExpectedRowType.NAME)), "A row a test expects its request changed."));
        return files;
    }

    // The RestAssured filters every request goes through, the login by a mailed code where each test replays one
    private static Map<String, String> filters(final String main, final boolean login) {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put(RedirectsType.NAME, written(main, RedirectsType.of(), "Follows each redirect by hand."));
        files.put(CsrfTokenType.NAME, written(main, CsrfTokenType.of(), "Sends the application's CSRF token back"
                + " with each request."));
        if (login) {
            files.put(MailedLoginType.NAME, written(main, MailedLoginType.of(), "Logs in by the code the"
                    + " application mails, before each test's first request."));
        }
        return files;
    }

    // Json and SetupRequests, where no source names them: a run that sent no JSON body, or no class that sends a
    // request first
    static List<String> unused(final Collection<String> sources) {
        final List<String> unused = Stream.of(JsonType.NAME, SETUP_REQUESTS).filter(name -> sources.stream()
                .noneMatch(source -> source.contains(name + ".") && !source.contains("class " + name + " ")))
                .collect(Collectors.toList());
        if (sources.stream().noneMatch(source -> source.contains("@" + ExpectedToFailType.NAME + "("))) {
            unused.add(ExpectedToFailType.NAME);
        }
        return unused;
    }

    private static String written(final String main, final TypeSpec type, final String what) {
        return TestClass.file(main, type, WRITTEN_BY + what).build().toString();
    }

    private static TypeSpec setupRequests(final Map<Integer, String> names) {
        final TypeSpec.Builder type = TypeSpec.classBuilder(SETUP_REQUESTS).addModifiers(Modifier.PUBLIC,
                Modifier.FINAL).addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build());
        names.forEach((place, name) -> type.addField(FieldSpec.builder(int.class, name, Modifier.PUBLIC,
                Modifier.STATIC, Modifier.FINAL).initializer("$L", place).build()));
        return type.build();
    }
}
