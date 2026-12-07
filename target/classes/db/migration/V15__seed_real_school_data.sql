-- V15__seed_real_school_data.sql

DO $$ 
DECLARE
    -- Teacher UUIDs
    t1 UUID := 'a1111111-e1f1-4111-a111-c1d1e1f1a1b1';
    t2 UUID := 'a1111111-e1f1-4111-a111-c1d1e1f1a1b2';
    t3 UUID := 'a1111111-e1f1-4111-a111-c1d1e1f1a1b3';
    t4 UUID := 'a1111111-e1f1-4111-a111-c1d1e1f1a1b4';
    t5 UUID := 'a1111111-e1f1-4111-a111-c1d1e1f1a1b5';
    
    -- Class UUIDs
    c1 UUID := 'd1111111-e1f1-4111-a111-c1d1e1f1a1b1';
    c2 UUID := 'd1111111-e1f1-4111-a111-c1d1e1f1a1b2';
    c3 UUID := 'd1111111-e1f1-4111-a111-c1d1e1f1a1b3';

    -- Password hash for 'password' (bcrypt)
    pwd VARCHAR := '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HCGKKPIu8.K8/T5G3sAOS';
    
    stu_user UUID;
    stu_entity UUID;
BEGIN
    -- 1. Insert teacher users
    INSERT INTO users (id, username, email, phone, password_hash, role, first_name, last_name) VALUES
    (t1, 'teacher.turing', 'turing@school.com', '555-1001', pwd, 'TEACHER', 'Alan', 'Turing'),
    (t2, 'teacher.curie', 'curie@school.com', '555-1002', pwd, 'TEACHER', 'Marie', 'Curie'),
    (t3, 'teacher.newton', 'newton@school.com', '555-1003', pwd, 'TEACHER', 'Isaac', 'Newton'),
    (t4, 'teacher.darwin', 'darwin@school.com', '555-1004', pwd, 'TEACHER', 'Charles', 'Darwin'),
    (t5, 'teacher.tesla', 'tesla@school.com', '555-1005', pwd, 'TEACHER', 'Nikola', 'Tesla');
    
    INSERT INTO teachers (id, user_id, employee_id, department) VALUES
    (gen_random_uuid(), t1, 'EMP-120', 'Computer Science'),
    (gen_random_uuid(), t2, 'EMP-121', 'Chemistry'),
    (gen_random_uuid(), t3, 'EMP-122', 'Physics'),
    (gen_random_uuid(), t4, 'EMP-123', 'Biology'),
    (gen_random_uuid(), t5, 'EMP-124', 'Engineering');

    -- 2. Insert Classes
    INSERT INTO classes (id, name, grade_level, homeroom_teacher_id) VALUES
    (c1, '10A - Advanced Science', 10, t1),
    (c2, '10B - Foundations', 10, t2),
    (c3, '11A - AP Physics', 11, t3);
    
    -- 3. Insert 30 Students
    FOR i IN 1..30 LOOP
       stu_user := gen_random_uuid();
       stu_entity := gen_random_uuid();
       
       INSERT INTO users (id, username, email, password_hash, role, first_name, last_name)
       VALUES (stu_user, 'student.25.' || i, 'stu25_' || i || '@school.com', pwd, 'STUDENT', 'TestStudent', 'Num' || i);
           
       IF i <= 10 THEN
           INSERT INTO students (id, user_id, student_id, gender, class_id, performance_grade)
           VALUES (stu_entity, stu_user, 'STU-2500' || i, CASE WHEN i % 2 = 0 THEN 'Female' ELSE 'Male' END, c1, 'A');
       ELSIF i <= 20 THEN
           INSERT INTO students (id, user_id, student_id, gender, class_id, performance_grade)
           VALUES (stu_entity, stu_user, 'STU-2500' || i, CASE WHEN i % 2 = 0 THEN 'Female' ELSE 'Male' END, c2, 'B');
       ELSE
           INSERT INTO students (id, user_id, student_id, gender, class_id, performance_grade)
           VALUES (stu_entity, stu_user, 'STU-2500' || i, CASE WHEN i % 2 = 0 THEN 'Female' ELSE 'Male' END, c3, 'A');
       END IF;
    END LOOP;
END $$;
