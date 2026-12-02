# A string after a type name is a literal of that type, so it is checked with one of that type.
== sql
SELECT * FROM jobs WHERE started < now() - INTERVAL '1 day' AND day = DATE '2024-01-31'
== shape
SELECT * FROM jobs WHERE started < now() - INTERVAL ? AND day = DATE ?
== placeholders
typed:interval typed:date
