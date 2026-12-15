-- The HR schema's core, in Oracle's own SQL, as a team would keep it: written for this example, modelled on the
-- tables of Oracle's HR sample schema.
CREATE TABLE jobs (
    job_id VARCHAR2(10) PRIMARY KEY,
    job_title VARCHAR2(35) NOT NULL,
    min_salary NUMBER(6),
    max_salary NUMBER(6)
);
CREATE TABLE departments (
    department_id NUMBER(4) PRIMARY KEY,
    department_name VARCHAR2(30) NOT NULL
);
CREATE TABLE employees (
    employee_id NUMBER(6) PRIMARY KEY,
    first_name VARCHAR2(20),
    last_name VARCHAR2(25) NOT NULL,
    email VARCHAR2(25) NOT NULL UNIQUE,
    hire_date DATE NOT NULL,
    job_id VARCHAR2(10) NOT NULL REFERENCES jobs (job_id),
    salary NUMBER(8,2),
    commission_pct NUMBER(2,2),
    department_id NUMBER(4) REFERENCES departments (department_id)
);
CREATE SEQUENCE employees_seq START WITH 207 INCREMENT BY 1;
INSERT INTO jobs VALUES ('AD_PRES', 'President', 20080, 40000);
INSERT INTO jobs VALUES ('IT_PROG', 'Programmer', 4000, 10000);
INSERT INTO jobs VALUES ('SA_REP', 'Sales Representative', 6000, 12008);
INSERT INTO departments VALUES (60, 'IT');
INSERT INTO departments VALUES (80, 'Sales');
INSERT INTO departments VALUES (90, 'Executive');
INSERT INTO employees VALUES (100, 'Steven', 'King', 'SKING', DATE '2003-06-17', 'AD_PRES', 24000, NULL, 90);
INSERT INTO employees VALUES (103, 'Alexander', 'Hunold', 'AHUNOLD', DATE '2006-01-03', 'IT_PROG', 9000, NULL, 60);
INSERT INTO employees VALUES (104, 'Bruce', 'Ernst', 'BERNST', DATE '2007-05-21', 'IT_PROG', 6000, NULL, 60);
INSERT INTO employees VALUES (150, 'Peter', 'Tucker', 'PTUCKER', DATE '2005-01-30', 'SA_REP', 10000, .3, 80);
