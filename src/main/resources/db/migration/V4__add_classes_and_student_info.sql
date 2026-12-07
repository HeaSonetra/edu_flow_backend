ALTER TABLE students ADD COLUMN class_id UUID;
ALTER TABLE students ADD CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES classes(id);

ALTER TABLE students ADD COLUMN gender VARCHAR(10);
ALTER TABLE students ADD COLUMN performance_grade VARCHAR(10);
