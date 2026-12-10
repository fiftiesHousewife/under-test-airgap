-- A table of four rates, for RowChangesTest
CREATE TABLE rates (id INTEGER PRIMARY KEY, name VARCHAR(9), percentage NUMERIC(9, 2), seen TIMESTAMP);
INSERT INTO rates VALUES (1, 'kept', 1.50, NULL), (2, 'old', 2.00, NULL), (3, 'gone', 3.00, NULL), (4, 'seen', 4.00, NULL);
