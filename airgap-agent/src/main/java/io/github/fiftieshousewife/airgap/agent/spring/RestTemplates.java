package io.github.fiftieshousewife.airgap.agent.spring;

// What RestTemplate's doExecute is about to read an answer for, from its arguments: the URL, the method, and the
// type, held by the request callback and by the extractor (or one it wraps, as ResponseEntity's does). The callback
// comes first and holds no converters, so the converters are the extractor's, or else those of the RestTemplate whose
// callback it is.
final class RestTemplates {

    private static final int DEEPEST = 2;

    private RestTemplates() {
    }

    // {method, URL, type, parser}, or nothing
    static String[] request(final String url, final Object... arguments) {
        final Object uri = named(url, arguments);
        final Object method = named("HttpMethod", arguments);
        final Object extractor = extractorAmong(arguments);
        if (uri == null || method == null || extractor == null) {
            return new String[0];
        }
        return new String[] {String.valueOf(method), String.valueOf(uri),
            Reflected.typeName(Reflected.field(extractor, "responseType")), parser(arguments)};
    }

    private static Object extractorAmong(final Object... arguments) {
        for (final Object argument : arguments) {
            final Object extractor = argument == null ? null : extractor(argument, 0);
            if (extractor != null) {
                return extractor;
            }
        }
        return null;
    }

    // The JSON library of the first argument with converters, its own or its RestTemplate's
    private static String parser(final Object... arguments) {
        for (final Object argument : arguments) {
            final Object own = Reflected.field(argument, "messageConverters");
            final Object converters = own != null ? own
                    : Reflected.field(Reflected.field(argument, "this$0"), "messageConverters");
            if (converters instanceof Iterable) {
                return Reflected.parser((Iterable<?>) converters);
            }
        }
        return "";
    }

    // The first argument whose class's name ends so, or null
    private static Object named(final String ending, final Object... arguments) {
        for (final Object argument : arguments) {
            if (argument != null && argument.getClass().getName().endsWith(ending)) {
                return argument;
            }
        }
        return null;
    }

    // The extractor that holds the answer's type: this one, or the one it wraps
    private static Object extractor(final Object candidate, final int depth) {
        if (Reflected.typeName(Reflected.field(candidate, "responseType")) != null) {
            return candidate;
        }
        final Object delegate = Reflected.field(candidate, "delegate");
        return delegate == null || depth > DEEPEST ? null : extractor(delegate, depth + 1);
    }
}
