# However many values an IN list holds, the statement has one shape.
== sql
SELECT a FROM t WHERE id IN (1, 2, 3) AND kind IN ('a')
== shape
SELECT a FROM t WHERE id IN(?) AND kind IN(?)
== placeholders
number string
