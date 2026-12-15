# Comments are dropped, values in them included, and block comments may hold others.
== sql
SELECT /* the 'secret' /* nested */ one */ a -- note 'x'
FROM t
== shape
SELECT a FROM t
== placeholders
