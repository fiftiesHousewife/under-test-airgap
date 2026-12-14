CREATE TABLE x_registered_table (registered_table_name VARCHAR(50) PRIMARY KEY, application_table_name VARCHAR(50));
CREATE TABLE m_role (id BIGINT PRIMARY KEY, name VARCHAR(50));
CREATE TABLE m_appuser_role (appuser_id BIGINT, role_id BIGINT REFERENCES m_role (id));
