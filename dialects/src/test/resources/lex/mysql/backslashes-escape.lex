# In MySQL a backslash escapes in every string, so \' is part of it.
== sql
SELECT * FROM reader_info WHERE name = 'O\'Brien' AND note = 'a \\ path'
== shape
SELECT * FROM reader_info WHERE name = ? AND note = ?
== placeholders
string string
