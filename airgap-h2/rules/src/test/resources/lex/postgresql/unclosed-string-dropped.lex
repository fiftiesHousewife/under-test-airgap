# A statement that can't be read to its end is dropped, since what follows the quote may be a value.
== sql
SELECT a FROM t WHERE b = 'never closed
== dropped
unlexable
