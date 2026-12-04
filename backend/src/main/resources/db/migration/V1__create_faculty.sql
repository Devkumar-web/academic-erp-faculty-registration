CREATE TABLE departments (
    department_id integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(100) NOT NULL UNIQUE
);
CREATE TABLE employees (
    employee_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name varchar(80) NOT NULL,
    last_name varchar(80) NOT NULL,
    email varchar(254) NOT NULL UNIQUE,
    title varchar(80) NOT NULL,
    photograph_path varchar(64) NOT NULL UNIQUE,
    department integer NOT NULL
);
CREATE TABLE courses (
    course_id integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    course_code varchar(12) NOT NULL UNIQUE,
    name varchar(120) NOT NULL
);
CREATE TABLE course_schedule (
    id integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    course_id integer NOT NULL,
    day smallint NOT NULL,
    start_time time NOT NULL,
    end_time time NOT NULL,
    room varchar(16) NOT NULL,
    building varchar(64) NOT NULL
);
CREATE TABLE faculty_courses (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    faculty bigint NOT NULL,
    course_id integer NOT NULL,
    UNIQUE (faculty, course_id)
);
