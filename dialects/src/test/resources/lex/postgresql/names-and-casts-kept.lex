# Quoted names, casts, parameters by number and Postgres's operators stay as they are.
== sql
SELECT "Name", '5'::int, $1, doc->>'key' FROM "Order" o WHERE o.tags @> ARRAY['x']
== shape
SELECT "Name", ?::int, $1, doc ->> ? FROM "Order" o WHERE o.tags @> ARRAY[?]
== placeholders
string string string
