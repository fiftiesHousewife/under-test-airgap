# In MySQL, double quotes make a string, not a name; backticks quote a name.
== sql
SELECT `book_id` FROM `book_info` WHERE name = "Clean Code" # a comment
== shape
SELECT `book_id` FROM `book_info` WHERE name = ?
== placeholders
string
