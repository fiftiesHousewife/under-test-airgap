# However many values an IN list or a VALUES clause holds, the statement has one shape.
== sql
INSERT INTO t (a, b) VALUES (1, 'x'), (2, 'y'), (3, 'z')
== shape
INSERT INTO t(a, b) VALUES(?, ?)
== placeholders
number string
