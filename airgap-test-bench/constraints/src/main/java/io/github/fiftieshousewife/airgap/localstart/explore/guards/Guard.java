package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * The check an exception was thrown on: a method of an entity returning true or false, the table the entity is kept
 * in, as its JPA Table annotation names it, the result that passes it, the
 * columns its fields are kept in, and the constants the code it runs compares with. For a check that compares a
 * column with a constant, the value the column must hold to pass it, as the entity keeps it, else null.
 */
@Value
@Builder(toBuilder = true)
public class Guard {

    String entity;
    String table;
    String method;
    String descriptor;
    boolean passes;
    Map<String, String> columns;
    @Singular
    List<Object> candidates;
    String passing;
}
