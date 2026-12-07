-- V17: Enhance exams table for Cambodian High School levels (Grades 7-12) and seed standard subjects
ALTER TABLE exams ADD COLUMN IF NOT EXISTS grade_level INTEGER;
ALTER TABLE exams ADD COLUMN IF NOT EXISTS academic_month VARCHAR(50);
ALTER TABLE exams ADD COLUMN IF NOT EXISTS subjects TEXT;
ALTER TABLE exams ADD COLUMN IF NOT EXISTS description TEXT;

-- Seed standard high school subjects if not existing
INSERT INTO subjects (id, name, code, description) VALUES
    (gen_random_uuid(), 'ភាសាខ្មែរ (Khmer)', 'KHM', 'ភាសាខ្មែរ និងអក្សរសិល្ប៍'),
    (gen_random_uuid(), 'គណិតវិទ្យា (Mathematics)', 'MATH', 'គណិតវិទ្យា'),
    (gen_random_uuid(), 'រូបវិទ្យា (Physics)', 'PHYS', 'រូបវិទ្យា'),
    (gen_random_uuid(), 'គីមីវិទ្យា (Chemistry)', 'CHEM', 'គីមីវិទ្យា'),
    (gen_random_uuid(), 'ជីវវិទ្យា (Biology)', 'BIO', 'ជីវវិទ្យា'),
    (gen_random_uuid(), 'ប្រវត្តិវិទ្យា (History)', 'HIST', 'ប្រវត្តិវិទ្យា'),
    (gen_random_uuid(), 'ភូមិវិទ្យា (Geography)', 'GEO', 'ភូមិវិទ្យា'),
    (gen_random_uuid(), 'សីលធម៌-ពលរដ្ឋ (Civics)', 'CIV', 'សីលធម៌-ពលរដ្ឋវិជ្ជា'),
    (gen_random_uuid(), 'ផែនដីវិទ្យា (Earth Science)', 'EARTH', 'ផែនដី និងបរិស្ថានវិទ្យា'),
    (gen_random_uuid(), 'ភាសាអង់គ្លេស (English)', 'ENG', 'ភាសាអង់គ្លេស'),
    (gen_random_uuid(), 'ព័ត៌មានវិទ្យា (ICT)', 'ICT', 'កុំព្យូទ័រ និងព័ត៌មានវិទ្យា'),
    (gen_random_uuid(), 'អប់រំកាយ (PE)', 'PE', 'អប់រំកាយ និងកីឡា')
ON CONFLICT (code) DO NOTHING;
