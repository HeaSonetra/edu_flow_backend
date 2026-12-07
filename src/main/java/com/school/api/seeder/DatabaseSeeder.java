package com.school.api.seeder;

import com.school.api.entity.Role;
import com.school.api.entity.School;
import com.school.api.entity.User;
import com.school.api.entity.SchoolClass;
import com.school.api.entity.Student;
import com.school.api.repository.SchoolRepository;
import com.school.api.repository.UserRepository;
import com.school.api.repository.SchoolClassRepository;
import com.school.api.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        log.info("Running Database Seeder...");

        // 1. Seed Default School
        if (schoolRepository.count() == 0) {
            School school = School.builder()
                    .name("Default System School")
                    .address("123 Education Lane")
                    .build();
            schoolRepository.save(school);
            log.info("Seeded default school.");
        }

        // 2. Seed Super Admin
        userRepository.findByEmail("admin@school.com").ifPresentOrElse(
                user -> {
                    // Update password for existing user
                    user.setPassword(passwordEncoder.encode("Password123!"));
                    user.setRole(Role.SUPER_ADMIN);
                    userRepository.save(user);
                    log.info("Updated existing SUPER_ADMIN user: admin@school.com with fresh password.");
                },
                () -> {
                    // Create new user
                    User admin = User.builder()
                            .username("superadmin")
                            .email("admin@school.com")
                            .phone("+1234567890")
                            .password(passwordEncoder.encode("Password123!"))
                            .role(Role.SUPER_ADMIN)
                            .firstName("Super")
                            .lastName("Admin")
                            .active(true)
                            .build();
                    userRepository.save(admin);
                    log.info("Seeded SUPER_ADMIN user: admin@school.com");
                });

        // 2.5 Force reset textteacher password for debugging
        userRepository.findByEmail("testteacher@gmail.com").ifPresent(teacher -> {
            teacher.setPassword(passwordEncoder.encode("Password123!"));
            userRepository.save(teacher);
            log.info("Force-reset password for testteacher@gmail.com to Password123!");
        });

        // 3. Activate all legacy disabled users (from the previous bug)
        userRepository.findAll().forEach(user -> {
            if (!user.isActive()) {
                user.setActive(true);
                userRepository.save(user);
            }
        });

        // 4. Seed Class 10A and Students
        SchoolClass class10A = schoolClassRepository.findByClassName("10A").orElseGet(() -> {
            SchoolClass c = SchoolClass.builder().className("10A").gradeLevel(10).build();
            return schoolClassRepository.save(c);
        });

        if (studentRepository.findBySchoolClass_ClassName("10A").isEmpty()) {
            String[][] userRecords = {
                    { "Alice", "Rodriguez", "Female", "A", "STU10A001" },
                    { "Alice", "Williams", "Female", "B+", "STU10A002" },
                    { "Mason", "Rodriguez", "Male", "C+", "STU10A003" },
                    { "Hannah", "Garcia", "Female", "B+", "STU10A004" },
                    { "Alice", "Brown", "Female", "B", "STU10A005" }
            };
            for (int i = 0; i < userRecords.length; i++) {
                String[] r = userRecords[i];
                User u = User.builder()
                        .username("student10A_" + i)
                        .email("student10A_" + i + "@school.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.STUDENT)
                        .firstName(r[0])
                        .lastName(r[1])
                        .active(true)
                        .build();
                userRepository.save(u);

                Student s = Student.builder()
                        .user(u)
                        .studentId(r[4])
                        .schoolClass(class10A)
                        .gender(r[2])
                        .performanceGrade(r[3])
                        .build();
                studentRepository.save(s);
            }
            log.info("Seeded Class 10A and real students into DB.");
        }

        // 5. Seed Real Exams and Subjects for Dropdowns
        jdbcTemplate.execute("INSERT INTO exams (id, title, exam_type, exam_code) " +
                "SELECT gen_random_uuid(), 'September Midterm', 'MIDTERM', 'EXAM-2026-SEP-01' " +
                "WHERE NOT EXISTS (SELECT 1 FROM exams WHERE exam_code = 'EXAM-2026-SEP-01')");

        jdbcTemplate.execute("INSERT INTO subjects (id, name, code) " +
                "SELECT gen_random_uuid(), 'Mathematics', 'SUBJ-MATH' " +
                "WHERE NOT EXISTS (SELECT 1 FROM subjects WHERE code = 'SUBJ-MATH')");
    }
}
