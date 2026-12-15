package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import io.github.fiftieshousewife.airgap.localstart.openapi.errors.Mentions;
import java.util.Collection;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The field a sentence saying the application doesn't take one is about: the field named before the words saying so,
// as in "The parameter x is not supported"; else the first after them, as in "Unrecognized field x", unless a
// condition follows them, as in "not allowed for the total strategy", or they end in one, as in "supported only for
// semi-monthly repayment frequency", which names why rather than what
final class NotTakenFields {

    private static final Pattern CONDITION = Pattern.compile("\\s*(?:for|when|with|in|on|if|unless)\\b");
    private static final Pattern ENDS_IN_CONDITION = Pattern.compile("\\b(?:for|when|with)$");

    private NotTakenFields() {
    }

    static Set<String> in(final String sentence, final Collection<String> names) {
        final Matcher said = Mentions.NOT_TAKEN.matcher(sentence);
        said.find();
        final Set<String> before = FailureText.firstNamed(sentence.substring(0, said.start()), names);
        final String after = sentence.substring(said.end());
        return before.isEmpty() && !CONDITION.matcher(after).lookingAt() && !ENDS_IN_CONDITION.matcher(said.group())
                .find() ? FailureText.firstNamed(after, names) : before;
    }
}
