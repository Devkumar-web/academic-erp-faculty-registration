ALTER TABLE employees
    ADD CONSTRAINT fk_employee_department FOREIGN KEY (department) REFERENCES departments,
    ADD CONSTRAINT ck_employee_email CHECK (email = lower(trim(email))),
    ADD CONSTRAINT ck_employee_names CHECK (trim(first_name) <> '' AND trim(last_name) <> '' AND trim(title) <> '');
ALTER TABLE course_schedule
    ADD CONSTRAINT fk_schedule_course FOREIGN KEY (course_id) REFERENCES courses,
    ADD CONSTRAINT ck_weekday CHECK (day BETWEEN 1 AND 7),
    ADD CONSTRAINT ck_forward_interval CHECK (start_time < end_time),
    ADD CONSTRAINT uq_course_meeting UNIQUE (course_id, day, start_time);
ALTER TABLE faculty_courses
    ADD CONSTRAINT fk_assignment_employee FOREIGN KEY (faculty) REFERENCES employees,
    ADD CONSTRAINT fk_assignment_course FOREIGN KEY (course_id) REFERENCES courses;
CREATE INDEX idx_employee_department ON employees(department);
CREATE INDEX idx_assignment_course ON faculty_courses(course_id);
