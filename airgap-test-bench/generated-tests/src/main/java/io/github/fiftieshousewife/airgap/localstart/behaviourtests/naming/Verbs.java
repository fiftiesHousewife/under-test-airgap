package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import java.util.regex.Pattern;

// A verb's forms: gets as get, and get as getting; retrieve as retrieving, apply as applying, search as searching
final class Verbs {

    private static final Pattern ES = Pattern.compile(".*(ss|sh|ch|x|z)es");
    private static final Pattern DOUBLED = Pattern.compile("[^aeiou]*[aeiou][bdgmnprt]");
    private static final String ING_ENDING = "ing";

    private Verbs() {
    }

    static String base(final String thirdPerson) {
        if (thirdPerson.endsWith("ies")) {
            return thirdPerson.substring(0, thirdPerson.length() - "ies".length()) + "y";
        }
        if (!thirdPerson.endsWith("s") || thirdPerson.endsWith("ss")) {
            return thirdPerson;
        }
        return thirdPerson.substring(0, thirdPerson.length() - (ES.matcher(thirdPerson).matches() ? 2 : 1));
    }

    static String ing(final String base) {
        if (base.endsWith(ING_ENDING)) {
            return base;
        }
        if (base.endsWith("e") && !base.endsWith("ee")) {
            return base.substring(0, base.length() - 1) + ING_ENDING;
        }
        return (DOUBLED.matcher(base).matches() ? base + base.charAt(base.length() - 1) : base) + ING_ENDING;
    }
}
