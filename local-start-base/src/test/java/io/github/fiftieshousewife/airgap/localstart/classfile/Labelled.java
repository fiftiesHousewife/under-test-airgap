package io.github.fiftieshousewife.airgap.localstart.classfile;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// An annotation of each kind of value a class file can hold, for ClassFileTest
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@interface Labelled {
    String name();

    int size();

    ElementType kind();

    String[] tags();

    Class<?> type();
}
