# A dollar-quoted body is one string, whatever it holds, quotes and semicolons included.
== sql
DO $body$ BEGIN UPDATE t SET a = 'x'; END $body$
== shape
DO ?
== placeholders
string
