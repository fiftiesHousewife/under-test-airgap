package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

@SuppressFBWarnings(value = "EI_EXPOSE_REP",
        justification = "A fixture of an entity that hands out its embedded object, as JPA entities do")
public final class Embedded {

    private Detail detail;

    public Embedded(final String strategy, final String schedule) {
        this.detail = new Detail(strategy, schedule);
        check();
    }

    public void check() {
        if (getDetail().getStrategy() != null && "CUMULATIVE".equals(getDetail().getSchedule())) {
            throw new IllegalArgumentException("strategy.only.progressive");
        }
    }

    public Detail getDetail() {
        return detail;
    }

    public static class Detail {

        private String strategy;
        private String schedule;

        public Detail(final String strategy, final String schedule) {
            this.strategy = strategy;
            this.schedule = schedule;
        }

        public String getStrategy() {
            return strategy;
        }

        public void setStrategy(final String strategy) {
            this.strategy = strategy;
        }

        public String getSchedule() {
            return schedule;
        }

        public void setSchedule(final String schedule) {
            this.schedule = schedule;
        }
    }
}
