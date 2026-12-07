-- The ledger's schema, in Postgres's own SQL, as a team would keep it, with the accounts it starts with.
CREATE TABLE accounts (
    id INTEGER PRIMARY KEY,
    name VARCHAR(80) NOT NULL
);
CREATE TABLE entries (
    id SERIAL PRIMARY KEY,
    account_id INTEGER NOT NULL REFERENCES accounts (id),
    amount NUMERIC(12, 2) NOT NULL,
    booked_on DATE NOT NULL
);
INSERT INTO accounts (id, name) VALUES (1, 'Cash'), (2, 'Sales');
INSERT INTO entries (account_id, amount, booked_on) VALUES (1, 120.00, '2024-01-05'), (2, -120.00, '2024-01-05');
