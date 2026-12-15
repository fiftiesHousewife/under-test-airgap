package org.example.shop;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

// An application whose main class has no annotations: its main method adds the configuration, so starting the main
// class alone starts an empty context. Compiled and started by StartedThroughMainTest, through the class the test bench
// generates for its tests.
public class ShopApplication {

    @Import(Greetings.class)
    private static final class Configuration {
    }

    public static final class Greetings {
        @Bean
        public String greeting() {
            return "hello";
        }
    }

    public static void main(final String[] args) {
        new SpringApplicationBuilder(ShopApplication.class).sources(Configuration.class)
                .properties("spring.main.web-application-type=none", "spring.main.banner-mode=off").run(args);
    }
}
