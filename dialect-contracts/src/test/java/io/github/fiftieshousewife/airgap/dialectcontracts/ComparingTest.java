package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// What two databases name differently is written alike: types, and defaults; what remains different is listed by
// which side has it.
class ComparingTest {

    @Test
    void writesEachTypeAsBothDatabasesShareIt() {
        assertAll(
                () -> assertThat(Types.of("int4", 10, 0)).isEqualTo(Types.of("INTEGER", 32, 0)),
                () -> assertThat(Types.of("text", 2_147_483_647, 0)).isEqualTo(Types.of("CHARACTER VARYING",
                        1_000_000_000, 0)),
                () -> assertThat(Types.of("varchar", 100, 0)).isEqualTo("varchar(100)"),
                () -> assertThat(Types.of("bytea", 2_147_483_647, 0)).isEqualTo(Types.of("BINARY VARYING", 1, 0)),
                () -> assertThat(Types.of("timestamptz", 35, 6)).isEqualTo("timestamptz(6)"),
                () -> assertThat(Types.of("numeric", 131_089, 0)).isEqualTo("numeric"),
                () -> assertThat(Types.of("jsonb", 0, 0)).isEqualTo("json"));
    }

    @Test
    void writesEachDefaultWithoutTheDatabasesSpelling() {
        assertAll(
                () -> assertThat(Values.defaultOf("'open'::character varying")).isEqualTo(" default 'open'"),
                () -> assertThat(Values.defaultOf("NULL::timestamp without time zone")).isEmpty(),
                () -> assertThat(Values.defaultOf("now()")).isEqualTo(Values.defaultOf("CURRENT_TIMESTAMP")),
                () -> assertThat(Values.defaultOf("(0)")).isEqualTo(" default 0"),
                () -> assertThat(Values.defaultOf(null)).isEmpty());
    }

    @Test
    void listsWhatOnlyOneSideHasBesideWhatTheOtherHasInstead() {
        final List<String> real = Arrays.asList("column t.a json", "table t");
        final List<String> standIn = Arrays.asList("column t.a text", "table t");
        assertThat(Differences.between(real, standIn)).containsExactly("- column t.a json", "+ column t.a text");
    }
}
