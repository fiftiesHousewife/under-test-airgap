# Setting a password in a later statement of several is found, and the whole is dropped.
== sql
SELECT 1; SET PASSWORD = PASSWORD('secret')
== dropped
credentials
