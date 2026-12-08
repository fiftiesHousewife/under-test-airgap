# A column named password, compared to a bound value, holds no secret: the statement is kept. (Dropping it hid a whole
# table in a trial.)
== sql
SELECT COUNT(*) FROM admin where admin_id = ? and password = ?
== shape
SELECT COUNT(*) FROM admin where admin_id = ? and password = ?
== placeholders
param param
