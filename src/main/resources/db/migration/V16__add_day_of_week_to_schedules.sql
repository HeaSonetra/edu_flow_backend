ALTER TABLE class_schedule_slots ADD COLUMN IF NOT EXISTS day_of_week VARCHAR(20) DEFAULT 'Monday';
ALTER TABLE teacher_classes ADD COLUMN IF NOT EXISTS day_of_week VARCHAR(20) DEFAULT 'Monday';
