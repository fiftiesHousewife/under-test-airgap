# A string and a number become placeholders of their kinds; a placeholder already there stays one.
== sql
SELECT * FROM orders WHERE status = 'open' AND total > 10.5 AND id = ?
== shape
SELECT * FROM orders WHERE status = ? AND total > ? AND id = ?
== placeholders
string number param
