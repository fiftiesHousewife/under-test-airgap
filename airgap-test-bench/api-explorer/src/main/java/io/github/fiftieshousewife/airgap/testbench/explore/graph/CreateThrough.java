package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Value;

/** A create sent through its handler's graph, for GraphCreates. */
public interface CreateThrough {

    /**
     * @param create the create, by its route
     * @return each field the route its graph chose needs a row for, with the row's table
     * @throws IOException if its handler or the application's records can't be read
     */
    Map<String, String> needs(String create) throws IOException;

    /**
     * @param create the create, by its route
     * @return the tables its code saves the rows it makes in
     * @throws IOException if its handler can't be read
     */
    Set<String> makes(String create) throws IOException;

    /**
     * @param create the create, by its route
     * @param given the values put in its body or its path
     * @param rows what makes more rows, as asked while it is sent
     * @return how it ended
     * @throws IOException if its handler can't be read or a request can't be sent
     */
    Made sent(String create, Map<String, Object> given, Rows rows) throws IOException;

    /** Makes a row a create turns out to need while it is sent, through the table's maker. */
    interface Rows {
        /**
         * @param field the field that needs the row
         * @param table the row's table
         * @return the key of the row made for the field, as the body sends it; none where the field isn't at the
         *     body's top, no create makes the table, its maker got no 2xx, or a row was asked for the field already
         * @throws IOException if a maker's handler can't be read or its request can't be sent
         */
        Optional<Object> made(String field, String table) throws IOException;
    }

    /** How a create ended, and the key of each row it made, by table. */
    @Value
    class Made {
        Next end;
        Map<String, String> keys;
    }
}
