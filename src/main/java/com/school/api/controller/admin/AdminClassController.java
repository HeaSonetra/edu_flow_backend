package com.school.api.controller.admin;

import com.school.api.common.ApiResponse;
import com.school.api.entity.SchoolClass;
import com.school.api.entity.Student;
import com.school.api.entity.Teacher;
import com.school.api.entity.User;
import com.school.api.repository.SchoolClassRepository;
import com.school.api.repository.StudentRepository;
import com.school.api.repository.TeacherRepository;
import com.school.api.repository.UserRepository;
import com.school.api.repository.ClassScheduleSlotRepository;
import com.school.api.entity.ClassScheduleSlot;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import java.util.List;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/classes")
@RequiredArgsConstructor
public class AdminClassController {

    private final SchoolClassRepository schoolClassRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final ClassScheduleSlotRepository classScheduleSlotRepository;

    @PostMapping("/create")
    public ResponseEntity<ApiResponse<SchoolClass>> createClass(@RequestBody Map<String, Object> payload) {
        String className = (String) payload.get("className");
        Integer gradeLevel = payload.get("gradeLevel") != null ? Integer.parseInt(payload.get("gradeLevel").toString())
                : 10;

        SchoolClass newClass = SchoolClass.builder()
                .className(className)
                .gradeLevel(gradeLevel)
                .build();
        newClass = schoolClassRepository.save(newClass);

        return ResponseEntity.ok(ApiResponse.success(newClass, "Class created successfully"));
    }

    @PostMapping("/{classIdentifier}/assign-teacher")
    public ResponseEntity<ApiResponse<Void>> assignTeacher(@PathVariable String classIdentifier,
            @RequestBody Map<String, String> payload) {
        String teacherIdStr = payload.get("teacherId");
        String subject = payload.get("subject");
        String dayOfWeek = payload.get("dayOfWeek");
        if (dayOfWeek == null || dayOfWeek.trim().isEmpty()) {
            dayOfWeek = "Monday";
        }
        String scheduleTime = payload.get("scheduleTime");
        if (scheduleTime == null || scheduleTime.trim().isEmpty()) {
            scheduleTime = "08:00 - 09:30";
        }

        Optional<SchoolClass> classOpt;
        try {
            classOpt = schoolClassRepository.findById(UUID.fromString(classIdentifier));
        } catch (IllegalArgumentException e) {
            classOpt = schoolClassRepository.findByClassName(classIdentifier);
        }
        if (classOpt.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Class not found"));

        Optional<Teacher> teacherOpt = teacherRepository.findById(UUID.fromString(teacherIdStr));
        if (teacherOpt.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Teacher not found"));

        Teacher teacher = teacherOpt.get();
        SchoolClass schoolClass = classOpt.get();

        // 1. Teacher Collision Check: Is this teacher booked on THIS day at THIS time in ANY class across the school?
        List<ClassScheduleSlot> teacherSlots = classScheduleSlotRepository.findAll().stream()
                .filter(s -> s.getTeacher() != null && s.getTeacher().getId().equals(teacher.getId()))
                .toList();

        for (ClassScheduleSlot existing : teacherSlots) {
            if (isDayAndScheduleOverlap(existing.getDayOfWeek(), existing.getScheduleTime(), dayOfWeek, scheduleTime)) {
                String teacherName = teacher.getUser().getFirstName() + " " + teacher.getUser().getLastName();
                String otherClass = existing.getSchoolClass() != null ? existing.getSchoolClass().getClassName() : "another class";
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        "Teacher Collision: " + teacherName + " is already teaching " + existing.getSubject()
                                + " in Class " + otherClass + " on " + existing.getDayOfWeek() + " at "
                                + existing.getScheduleTime() + ". Please choose an available time slot or different teacher."));
            }
        }

        // 2. Class Collision Check: Does this class already have a slot at this day and time?
        List<ClassScheduleSlot> classSlots = classScheduleSlotRepository.findBySchoolClass_Id(schoolClass.getId());
        for (ClassScheduleSlot existing : classSlots) {
            if (isDayAndScheduleOverlap(existing.getDayOfWeek(), existing.getScheduleTime(), dayOfWeek, scheduleTime)) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        "Class Collision: Class " + schoolClass.getClassName() + " already has " + existing.getSubject()
                                + " scheduled on " + existing.getDayOfWeek() + " at " + existing.getScheduleTime() + "."));
            }
        }

        // Save new ClassScheduleSlot
        ClassScheduleSlot slot = ClassScheduleSlot.builder()
                .schoolClass(schoolClass)
                .teacher(teacher)
                .subject(subject != null && !subject.isEmpty() ? subject : "General")
                .dayOfWeek(dayOfWeek)
                .scheduleTime(scheduleTime)
                .build();
        classScheduleSlotRepository.save(slot);

        // Also record/sync TeacherClassMapping
        com.school.api.entity.TeacherClassMapping.TeacherClassId mappingId = new com.school.api.entity.TeacherClassMapping.TeacherClassId(
                teacher.getId(), schoolClass.getId());

        com.school.api.entity.TeacherClassMapping assignment = com.school.api.entity.TeacherClassMapping.builder()
                .id(mappingId)
                .teacher(teacher)
                .schoolClass(schoolClass)
                .subject(slot.getSubject())
                .dayOfWeek(slot.getDayOfWeek())
                .scheduleTime(slot.getScheduleTime())
                .build();

        teacher.getAssignments().removeIf(a -> a.getSchoolClass().getId().equals(schoolClass.getId()));
        teacher.getAssignments().add(assignment);
        teacherRepository.save(teacher);

        return ResponseEntity.ok(ApiResponse.success(null, "Teacher assigned to class successfully!"));
    }

    @PostMapping("/{classIdentifier}/homeroom-teacher")
    public ResponseEntity<ApiResponse<Void>> assignHomeroomTeacher(@PathVariable String classIdentifier,
            @RequestBody Map<String, String> payload) {
        String teacherIdStr = payload.get("teacherId");
        Optional<SchoolClass> classOpt;
        try {
            classOpt = schoolClassRepository.findById(UUID.fromString(classIdentifier));
        } catch (IllegalArgumentException e) {
            classOpt = schoolClassRepository.findByClassName(classIdentifier);
        }
        if (classOpt.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Class not found"));

        SchoolClass sc = classOpt.get();
        if (teacherIdStr == null || teacherIdStr.trim().isEmpty() || teacherIdStr.equals("none")) {
            sc.setHomeroomTeacher(null);
            schoolClassRepository.save(sc);
            return ResponseEntity.ok(ApiResponse.success(null, "Homeroom teacher removed"));
        }

        Optional<Teacher> teacherOpt = teacherRepository.findById(UUID.fromString(teacherIdStr));
        if (teacherOpt.isEmpty()) {
            Optional<Teacher> byUser = teacherRepository.findByUser_Id(UUID.fromString(teacherIdStr));
            if (byUser.isPresent()) {
                teacherOpt = byUser;
            } else {
                Optional<User> userOpt = userRepository.findById(UUID.fromString(teacherIdStr));
                if (userOpt.isPresent()) {
                    sc.setHomeroomTeacher(userOpt.get());
                    schoolClassRepository.save(sc);
                    return ResponseEntity.ok(ApiResponse.success(null, "Homeroom teacher (គ្រូបន្ទុកថ្នាក់) assigned successfully!"));
                }
                return ResponseEntity.badRequest().body(ApiResponse.error("Teacher not found"));
            }
        }

        sc.setHomeroomTeacher(teacherOpt.get().getUser());
        schoolClassRepository.save(sc);

        return ResponseEntity.ok(ApiResponse.success(null, "Homeroom teacher (គ្រូបន្ទុកថ្នាក់) assigned successfully!"));
    }

    @GetMapping("/{classIdentifier}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getClassDetails(@PathVariable String classIdentifier) {
        Optional<SchoolClass> classOpt;
        try {
            classOpt = schoolClassRepository.findById(UUID.fromString(classIdentifier));
        } catch (IllegalArgumentException e) {
            classOpt = schoolClassRepository.findByClassName(classIdentifier);
        }
        if (classOpt.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Class not found"));

        SchoolClass sc = classOpt.get();
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", sc.getClassName());
        map.put("uuid", sc.getId().toString());
        map.put("name", sc.getClassName());
        map.put("gradeLevel", sc.getGradeLevel());
        if (sc.getHomeroomTeacher() != null) {
            map.put("homeroomTeacherId", sc.getHomeroomTeacher().getId().toString());
            map.put("homeroomTeacherName", sc.getHomeroomTeacher().getFirstName() + " " + sc.getHomeroomTeacher().getLastName());
            map.put("homeroomTeacherEmail", sc.getHomeroomTeacher().getEmail());
        } else {
            map.put("homeroomTeacherId", null);
            map.put("homeroomTeacherName", "Unassigned (មិនទាន់ចាត់តាំង)");
            map.put("homeroomTeacherEmail", "");
        }
        return ResponseEntity.ok(ApiResponse.success(map, "Class details fetched"));
    }

    @PostMapping("/{classIdentifier}/add-student")
    public ResponseEntity<ApiResponse<Void>> addStudent(@PathVariable String classIdentifier,
            @RequestBody Map<String, String> payload) {
        String studentIdStr = payload.get("studentId");

        Optional<SchoolClass> classOpt;
        try {
            classOpt = schoolClassRepository.findById(UUID.fromString(classIdentifier));
        } catch (IllegalArgumentException e) {
            classOpt = schoolClassRepository.findByClassName(classIdentifier);
        }
        if (classOpt.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Class not found"));

        Optional<Student> studentOpt = studentRepository.findById(UUID.fromString(studentIdStr));
        if (studentOpt.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Student not found"));

        Student student = studentOpt.get();
        student.setSchoolClass(classOpt.get());
        studentRepository.save(student);

        return ResponseEntity.ok(ApiResponse.success(null, "Student added to class successfully!"));
    }

    @GetMapping("/{classIdentifier}/students")
    public ResponseEntity<ApiResponse<java.util.List<Map<String, String>>>> getClassStudents(
            @PathVariable String classIdentifier) {
        Optional<SchoolClass> classOpt;
        try {
            classOpt = schoolClassRepository.findById(UUID.fromString(classIdentifier));
        } catch (IllegalArgumentException e) {
            classOpt = schoolClassRepository.findByClassName(classIdentifier);
        }
        if (classOpt.isEmpty())
            return ResponseEntity.badRequest()
                    .body(ApiResponse.<java.util.List<Map<String, String>>>error("Class not found"));

        java.util.List<Map<String, String>> result = studentRepository
                .findBySchoolClass_ClassName(classOpt.get().getClassName())
                .stream().map(s -> {
                    Map<String, String> m = new java.util.HashMap<>();
                    m.put("id", s.getId().toString());
                    m.put("name", s.getUser().getFirstName() + " " + s.getUser().getLastName());
                    m.put("studentId", s.getStudentId());
                    m.put("email", s.getUser().getEmail());
                    m.put("gender", s.getGender() != null ? s.getGender() : "Unknown");
                    m.put("grade", s.getPerformanceGrade() != null ? s.getPerformanceGrade() : "N/A");
                    m.put("status", s.getUser().isActive() ? "Active" : "Inactive");
                    m.put("phone", s.getUser().getPhone() != null ? s.getUser().getPhone() : "N/A");
                    return m;
                }).collect(java.util.stream.Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success(result, "Students fetched"));
    }

    private java.time.LocalTime parseTimeStr(String t) {
        if (t == null) return null;
        t = t.trim();
        try {
            return java.time.LocalTime.parse(t, java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception ignored) {}
        try {
            return java.time.LocalTime.parse(t, java.time.format.DateTimeFormatter.ofPattern("hh:mm a", java.util.Locale.ENGLISH));
        } catch (Exception ignored) {}
        try {
            return java.time.LocalTime.parse(t, java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH));
        } catch (Exception ignored) {}
        return null;
    }

    private boolean isTimeOverlap(String timeA, String timeB) {
        try {
            if (timeA == null || timeB == null) return false;
            if (timeA.equalsIgnoreCase(timeB)) return true;

            String[] t1 = timeA.split(" - ");
            String[] t2 = timeB.split(" - ");
            if (t1.length == 2 && t2.length == 2) {
                java.time.LocalTime start1 = parseTimeStr(t1[0]);
                java.time.LocalTime end1 = parseTimeStr(t1[1]);
                java.time.LocalTime start2 = parseTimeStr(t2[0]);
                java.time.LocalTime end2 = parseTimeStr(t2[1]);

                if (start1 != null && end1 != null && start2 != null && end2 != null) {
                    return start1.isBefore(end2) && start2.isBefore(end1);
                }
            }
            return timeA.equalsIgnoreCase(timeB);
        } catch (Exception e) {
            return timeA.equalsIgnoreCase(timeB);
        }
    }

    private boolean isDayAndScheduleOverlap(String dayA, String timeA, String dayB, String timeB) {
        if (dayA == null || dayA.trim().isEmpty()) dayA = "Monday";
        if (dayB == null || dayB.trim().isEmpty()) dayB = "Monday";
        if (!dayA.trim().equalsIgnoreCase(dayB.trim())) {
            return false;
        }
        return isTimeOverlap(timeA, timeB);
    }

    @PostMapping("/{classIdentifier}/schedule/slots")
    public ResponseEntity<ApiResponse<ClassScheduleSlot>> createScheduleSlot(@PathVariable String classIdentifier,
            @RequestBody Map<String, String> payload) {
        String subject = payload.get("subject");
        String dayOfWeek = payload.get("dayOfWeek");
        if (dayOfWeek == null || dayOfWeek.trim().isEmpty()) {
            dayOfWeek = "Monday";
        }
        String scheduleTime = payload.get("scheduleTime");

        Optional<SchoolClass> classOpt;
        try {
            classOpt = schoolClassRepository.findById(UUID.fromString(classIdentifier));
        } catch (IllegalArgumentException e) {
            classOpt = schoolClassRepository.findByClassName(classIdentifier);
        }
        if (classOpt.isEmpty())
            return ResponseEntity.badRequest().body(ApiResponse.error("Class not found"));
        SchoolClass schoolClass = classOpt.get();

        // 1. Class-Level Overlap Check: Ensure no other slot in THIS class overlaps on this day
        List<ClassScheduleSlot> existingClassSlots = classScheduleSlotRepository
                .findBySchoolClass_Id(schoolClass.getId());
        for (ClassScheduleSlot existingSlot : existingClassSlots) {
            if (isDayAndScheduleOverlap(existingSlot.getDayOfWeek(), existingSlot.getScheduleTime(), dayOfWeek, scheduleTime)) {
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Class Collision: This class already has an overlapping slot for "
                                + existingSlot.getSubject() + " on " + existingSlot.getDayOfWeek() + " at "
                                + existingSlot.getScheduleTime()));
            }
        }

        ClassScheduleSlot slot = ClassScheduleSlot.builder()
                .schoolClass(schoolClass)
                .subject(subject != null && !subject.isEmpty() ? subject : "General")
                .dayOfWeek(dayOfWeek)
                .scheduleTime(scheduleTime)
                .build();
        slot = classScheduleSlotRepository.save(slot);
        return ResponseEntity.ok(ApiResponse.success(slot, "Schedule slot created"));
    }

    @PostMapping("/{classIdentifier}/schedule/slots/{slotId}/assign")
    public ResponseEntity<ApiResponse<Void>> assignTeacherToSlot(@PathVariable String classIdentifier,
            @PathVariable UUID slotId,
            @RequestBody Map<String, String> payload) {
        String teacherIdStr = payload.get("teacherId");
        ClassScheduleSlot slot = classScheduleSlotRepository.findById(slotId).orElse(null);
        if (slot == null)
            return ResponseEntity.badRequest().body(ApiResponse.error("Slot not found"));

        Teacher teacher = teacherRepository.findById(UUID.fromString(teacherIdStr)).orElse(null);
        if (teacher == null)
            return ResponseEntity.badRequest().body(ApiResponse.error("Teacher not found"));

        // 2. Teacher-Level Overlap Check: Ensure THIS teacher is not booked in an
        // overlapping slot on the same day across ANY class anywhere in the school
        List<ClassScheduleSlot> allSlotsTeacher = classScheduleSlotRepository.findAll().stream()
                .filter(s -> s.getTeacher() != null && s.getTeacher().getId().equals(teacher.getId())).toList();
        for (ClassScheduleSlot existingSlot : allSlotsTeacher) {
            if (!existingSlot.getId().equals(slotId)
                    && isDayAndScheduleOverlap(existingSlot.getDayOfWeek(), existingSlot.getScheduleTime(),
                            slot.getDayOfWeek(), slot.getScheduleTime())) {
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Teacher Collision: " + teacher.getUser().getFirstName()
                                + " is already teaching " + existingSlot.getSubject() + " in Class "
                                + existingSlot.getSchoolClass().getClassName() + " on " + existingSlot.getDayOfWeek()
                                + " at " + existingSlot.getScheduleTime() + ". Please choose an available slot or different teacher."));
            }
        }

        slot.setTeacher(teacher);
        classScheduleSlotRepository.save(slot);
        return ResponseEntity.ok(ApiResponse.success(null, "Teacher assigned to slot successfully!"));
    }

    @PostMapping("/{classIdentifier}/schedule/slots/{slotId}/unassign")
    public ResponseEntity<ApiResponse<Void>> unassignTeacherFromSlot(@PathVariable String classIdentifier,
            @PathVariable UUID slotId) {
        ClassScheduleSlot slot = classScheduleSlotRepository.findById(slotId).orElse(null);
        if (slot == null)
            return ResponseEntity.badRequest().body(ApiResponse.error("Slot not found"));

        slot.setTeacher(null);
        classScheduleSlotRepository.save(slot);
        return ResponseEntity.ok(ApiResponse.success(null, "Teacher unassigned from slot!"));
    }

    @DeleteMapping("/{classIdentifier}/schedule/slots/{slotId}")
    public ResponseEntity<ApiResponse<Void>> deleteScheduleSlot(@PathVariable String classIdentifier,
            @PathVariable UUID slotId) {
        classScheduleSlotRepository.deleteById(slotId);
        return ResponseEntity.ok(ApiResponse.success(null, "Schedule slot deleted completely!"));
    }

    @GetMapping("/{classIdentifier}/schedule")
    public ResponseEntity<ApiResponse<java.util.List<Map<String, String>>>> getClassSchedule(
            @PathVariable String classIdentifier) {
        Optional<SchoolClass> classOpt;
        try {
            classOpt = schoolClassRepository.findById(UUID.fromString(classIdentifier));
        } catch (IllegalArgumentException e) {
            classOpt = schoolClassRepository.findByClassName(classIdentifier);
        }
        if (classOpt.isEmpty())
            return ResponseEntity.badRequest()
                    .body(ApiResponse.<java.util.List<Map<String, String>>>error("Class not found"));

        java.util.List<Map<String, String>> result = new java.util.ArrayList<>();
        SchoolClass targetClass = classOpt.get();

        java.util.List<ClassScheduleSlot> slots = classScheduleSlotRepository.findBySchoolClass_Id(targetClass.getId());
        for (ClassScheduleSlot slot : slots) {
            Map<String, String> m = new java.util.HashMap<>();
            m.put("slotId", slot.getId().toString());
            m.put("subject", slot.getSubject());
            m.put("dayOfWeek", slot.getDayOfWeek() != null ? slot.getDayOfWeek() : "Monday");
            m.put("scheduleTime", slot.getScheduleTime());

            if (slot.getTeacher() != null) {
                m.put("teacherId", slot.getTeacher().getId().toString());
                m.put("teacherName",
                        slot.getTeacher().getUser().getFirstName() + " " + slot.getTeacher().getUser().getLastName());
                m.put("teacherEmail", slot.getTeacher().getUser().getEmail());
            } else {
                m.put("teacherId", null);
                m.put("teacherName", "Unassigned");
                m.put("teacherEmail", "N/A");
            }
            result.add(m);
        }

        return ResponseEntity.ok(ApiResponse.success(result, "Schedule fetched"));
    }
}
