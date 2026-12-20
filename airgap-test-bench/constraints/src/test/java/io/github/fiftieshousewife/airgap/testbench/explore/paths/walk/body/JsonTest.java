package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class JsonTest {

    @Test
    @DisplayName("A body read and written again keeps its members' order, nesting and kinds")
    void writesWhatItReadsUnchanged() {
        final String text = "{\"b\":1,\"a\":[true,null,2.5,\"x\"],\"c\":{\"d\":\"e\"}}";
        assertThat(Json.write(Json.parse(text))).isEqualTo(text);
    }

    @Test
    @DisplayName("A whole number is read as a long")
    void readsAWholeNumberAsALong() {
        assertThat(Json.parse("[12]")).isEqualTo(Arrays.asList(12L));
    }

    @Test
    @DisplayName("Quotes and backslashes are escaped when written")
    void escapesWhatJsonRequires() {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("t", "a\"b\\c");
        assertThat(Json.write(body)).isEqualTo("{\"t\":\"a\\\"b\\\\c\"}");
    }

    @Test
    @DisplayName("An escaped character is read as the character")
    void readsAnEscapedCharacter() {
        assertThat(Json.parse("\"a\\u0041\\n\"")).isEqualTo("aA\n");
    }

    @Test
    @DisplayName("Empty objects and lists, white space, false, exponents and every escape are read")
    void readsEveryForm() {
        final String text = " { \"a\" : { } , \"b\" : [ ] ,\n\"c\":false,\"d\":1e2,\"e\":\"\\t\\r\\b\\f\\/\" } ";
        assertThat(Json.write(Json.parse(text)))
                .isEqualTo("{\"a\":{},\"b\":[],\"c\":false,\"d\":100,\"e\":\"\t\r\b\f/\"}");
    }
}
