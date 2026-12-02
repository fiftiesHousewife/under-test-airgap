# Postgres's E'..' strings escape with backslashes, so \' is part of the string.
== sql
SELECT E'it\'s here' AS x FROM t
== shape
SELECT ? AS x FROM t
== placeholders
string
