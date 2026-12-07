-- V18__cleanup_mvp_tables.sql
-- MVP cleanup: Drop notices and unused parent-related tables

DROP TABLE IF EXISTS notices CASCADE;
DROP TABLE IF EXISTS parents CASCADE;
DROP TABLE IF EXISTS student_parents CASCADE;

-- Safely remove parent_id from students if present
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'students' AND column_name = 'parent_id'
    ) THEN
        ALTER TABLE students DROP CONSTRAINT IF EXISTS students_parent_id_fkey;
        ALTER TABLE students DROP COLUMN parent_id;
    END IF;
END $$;
