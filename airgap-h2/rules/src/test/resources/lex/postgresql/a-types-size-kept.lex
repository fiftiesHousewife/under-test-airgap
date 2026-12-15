# The numbers in a type's size say what the type is, so they stay; a default's number is a value.
== sql
CREATE TABLE t (a VARCHAR(20) NOT NULL, b NUMERIC(10,2) DEFAULT 0, c CHARACTER VARYING(5))
== shape
CREATE TABLE t(a VARCHAR(20) NOT NULL, b NUMERIC(10, 2) DEFAULT ?, c CHARACTER VARYING(5))
== placeholders
number
