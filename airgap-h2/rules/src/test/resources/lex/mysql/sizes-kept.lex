# The numbers in a type's size stay; a default's is a value.
== sql
CREATE TABLE lend_list (ser_num BIGINT(20) NOT NULL AUTO_INCREMENT, price DECIMAL(10,2) DEFAULT 0, PRIMARY KEY (ser_num))
== shape
CREATE TABLE lend_list(ser_num BIGINT(20) NOT NULL AUTO_INCREMENT, price DECIMAL(10, 2) DEFAULT ?, PRIMARY KEY(ser_num))
== placeholders
number
