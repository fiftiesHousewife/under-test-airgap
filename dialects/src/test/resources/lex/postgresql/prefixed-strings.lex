# Hex, bit, national and Unicode strings are values too.
== sql
SELECT X'FF', B'101', N'name', U&'d\0061t' FROM t
== shape
SELECT ?, ?, ?, ? FROM t
== placeholders
string string string string
