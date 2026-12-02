# A quote doubled inside a string is part of it, not its end.
== sql
INSERT INTO notes (text) VALUES ('it''s mine, ''really''')
== shape
INSERT INTO notes(text) VALUES(?)
== placeholders
string
