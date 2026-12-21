package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls;

public class Wrapped {

    public String create(final String json) {
        return route(new Builder().createLoan().withJson(json).build());
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    static String route(final Wrapper wrapper) {
        if (wrapper.isNote()) {
            throw new IllegalArgumentException("note.route");
        }
        if (!wrapper.isLoan()) {
            throw new IllegalArgumentException("other.route");
        }
        if (wrapper.getJson().isEmpty()) {
            throw new IllegalArgumentException("json.empty");
        }
        return wrapper.getJson();
    }

    public static final class Builder {

        private String href;
        private String json;

        public Builder createLoan() {
            this.href = "/loans/" + "template".substring(4);
            return this;
        }

        public Builder withJson(final String text) {
            this.json = text;
            return this;
        }

        public Wrapper build() {
            return new Wrapper(href, json);
        }
    }

    public static final class Wrapper {

        private final String href;
        private final String json;

        Wrapper(final String href, final String json) {
            this.href = href;
            this.json = json;
        }

        public boolean isNote() {
            return href.startsWith("/notes/");
        }

        public boolean isLoan() {
            return href.endsWith("/late");
        }

        public String getJson() {
            return json;
        }
    }
}
