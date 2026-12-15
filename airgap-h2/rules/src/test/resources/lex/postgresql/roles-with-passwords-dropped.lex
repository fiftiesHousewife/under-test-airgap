# A role made with a password is dropped whole.
== sql
CREATE ROLE reporting WITH LOGIN PASSWORD 'secret'
== dropped
credentials
