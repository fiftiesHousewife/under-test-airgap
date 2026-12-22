package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import org.objectweb.asm.Type;

// The body's fields a saved row's column takes its value from. Those under another object made inside the value are
// that object's, not the column's: an event the application builds, a row the request itself makes with a static
// factory, which a join column pointing at it or an account number generated from it holds, and a field of an object
// path reading couldn't follow
final class ColumnFlows {

    private final Predicate<String> isEntity;

    ColumnFlows(final Predicate<String> isEntity) {
        this.isEntity = isEntity;
    }

    Set<String> of(final Term value) {
        final Set<String> fields = new TreeSet<>();
        if (value instanceof Merge) {
            ((Merge) value).getValues().forEach(branch -> fields.addAll(of(branch)));
        } else if (!isOthers(value)) {
            BodyPaths.collect(value, fields, 0);
            Terms.within(value)
                    .filter(this::isOthers)
                    .forEach(inner -> fields.removeAll(fieldsOf(inner)));
        }
        return fields;
    }

    private boolean isOthers(final Term value) {
        return isUnfollowed(value) || isOwnMade(value) || isEntityMade(value);
    }

    private static Set<String> fieldsOf(final Term t) {
        final Set<String> fields = new TreeSet<>();
        BodyPaths.collect(t, fields, 0);
        return fields;
    }

    private static boolean isUnfollowed(final Term value) {
        return value instanceof FieldRead && !(((FieldRead) value).getReceiver() instanceof Param);
    }

    // An object of the application's own classes, as the JDK's, a number or a date, holds the value it is made from;
    // so does a value a static factory makes that is no entity, as an enum's constant read by its name
    private static boolean isOwnMade(final Term value) {
        return value instanceof CallTo
                && "<init>".equals(((CallTo) value).getName())
                && !((CallTo) value).getOwner().startsWith("java/");
    }

    private boolean isEntityMade(final Term value) {
        if (!(value instanceof CallTo) || ((CallTo) value).getReceiver() != null) {
            return false;
        }
        final Type returned = Type.getReturnType(((CallTo) value).getDescriptor());
        return returned.getSort() == Type.OBJECT && isEntity.test(returned.getInternalName());
    }
}
