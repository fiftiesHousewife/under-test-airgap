# Setting a password is dropped whole, however it is written.
== sql
SET PASSWORD FOR 'app'@'%' = PASSWORD('secret')
== dropped
credentials
