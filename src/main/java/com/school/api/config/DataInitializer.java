package com.school.api.config;

import com.school.api.entity.Role;
import com.school.api.entity.User;
import com.school.api.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@Configuration
public class DataInitializer {

    @Bean
    @Transactional
    public CommandLineRunner seedDatabase(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            String encodedPassword = passwordEncoder.encode("Password123@");

            // Seed Admin
            if (userRepository.findByEmail("admin@school.com").isEmpty()) {
                User admin = User.builder()
                        .username("admin")
                        .email("admin@school.com")
                        .password(encodedPassword)
                        .role(Role.ADMIN)
                        .firstName("System")
                        .lastName("Admin")
                        .active(true)
                        .build();
                userRepository.save(admin);
            }

            // Seed Teacher
            if (userRepository.findByEmail("teacher@school.com").isEmpty()) {
                User teacherUser = User.builder()
                        .username("teacher")
                        .email("teacher@school.com")
                        .phone("012345678")
                        .password(encodedPassword)
                        .role(Role.TEACHER)
                        .firstName("John")
                        .lastName("Doe")
                        .active(true)
                        .build();

                // Usually we'd map it to the Teacher table if spring data repo existed for
                // Teacher,
                // but linking the User covers Auth. If there is a Teacher entity logic, it can
                // be extended here.
                userRepository.save(teacherUser);
            }

            // Seed Student
            if (userRepository.findByEmail("student@school.com").isEmpty()) {
                User studentUser = User.builder()
                        .username("student")
                        .email("student@school.com")
                        .phone("098765432")
                        .password(encodedPassword)
                        .role(Role.STUDENT)
                        .firstName("Jane")
                        .lastName("Smith")
                        .active(true)
                        .build();
                userRepository.save(studentUser);
            }
        };
    }
}
