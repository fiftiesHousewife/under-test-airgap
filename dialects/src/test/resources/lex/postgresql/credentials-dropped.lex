# A statement that may hold a password where no quotes mark it as a value is dropped whole.
== sql
ALTER USER app IDENTIFIED BY secret
== dropped
credentials
