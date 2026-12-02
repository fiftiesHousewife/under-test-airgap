# A password in a later statement of several sent together is found, and the whole is dropped.
== sql
SELECT 1; ALTER ROLE app WITH PASSWORD 'secret'
== dropped
credentials
