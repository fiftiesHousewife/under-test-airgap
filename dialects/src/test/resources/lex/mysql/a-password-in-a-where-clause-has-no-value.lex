# A password written into a statement as a literal is removed with the other literals.
== sql
UPDATE admin SET password = 'new secret' WHERE admin_id = 1
== shape
UPDATE admin SET password = ? WHERE admin_id = ?
== placeholders
string number
