package io.github.fiftieshousewife.airgap.testbench.behaviourtests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

// The tests written from the examples' kept behaviours follow the naming decision: each class in its group's package,
// named for its operation, and each test for its outcome, with no number in either and no name twice in a class
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Only the examples' own behaviours, named here")
class TestNamesTest {

    private static final Pattern CLASS = Pattern.compile("\\bclass (\\w+)");
    private static final Pattern METHOD = Pattern.compile("\\n    void (\\w+)\\(");
    private static final Pattern DIGIT = Pattern.compile("\\d");

    @Test
    void namesFollowTheDecisionForBothExamples() throws IOException {
        final List<String> wrong = new ArrayList<>();
        int classes = 0;
        for (final String example : new String[] {"petclinic", "oracle-hr"}) {
            final Map<String, String> tests = testsOf(example);
            classes += tests.size();
            tests.forEach((path, text) -> wrong.addAll(wrongIn(path, text)));
        }
        assertThat(classes > 0 ? wrong : Collections.singletonList("no test classes written")).isEmpty();
    }

    // Each test class written from the example's behaviours, by its path below the behaviours' package
    private static Map<String, String> testsOf(final String example) throws IOException {
        final String main = "org.example.SampleApplication";
        final String base = BehaviourTests.JAVA + TestClass.packageOf(main).replace('.', '/') + "/";
        final Map<String, String> tests = new TreeMap<>();
        final File behaviours = new File("../../example-applications/" + example + "/testing/airgap-behaviours.json");
        BehaviourTests.launching(behaviours, main, "settings.json").forEach((path, text) -> {
                    if (path.endsWith("Test.java") && path.indexOf('/', base.length()) >= 0) {
                        tests.put(path.substring(base.length()), text);
                    }
                });
        return tests;
    }

    private static List<String> wrongIn(final String path, final String text) {
        final List<String> wrong = new ArrayList<>();
        if (!path.contains("/")) {
            wrong.add(path + ": not in a group's package below the behaviours' own");
        }
        final Matcher type = CLASS.matcher(text);
        if (type.find() && DIGIT.matcher(type.group(1)).find()) {
            wrong.add(path + ": a number in the class's name");
        }
        wrong.addAll(wrongMethods(path, text));
        return wrong;
    }

    // Each test named with a number, or named as another in its class is
    private static List<String> wrongMethods(final String path, final String text) {
        final List<String> wrong = new ArrayList<>();
        final Set<String> seen = new HashSet<>();
        final Matcher method = METHOD.matcher(text);
        while (method.find()) {
            if (DIGIT.matcher(method.group(1)).find() || !seen.add(method.group(1))) {
                wrong.add(path + ": " + method.group(1));
            }
        }
        return wrong;
    }

    @Test
    void speaksATestsNameAsWords() {
        assertAll(
                () -> assertThat(Spoken.words("retrievesTheAccountingClosure"))
                        .isEqualTo("retrieves the accounting closure"),
                () -> assertThat(Spoken.words("isRejectedForItsURLAndId2"))
                        .isEqualTo("is rejected for its url and id2"));
    }
}
