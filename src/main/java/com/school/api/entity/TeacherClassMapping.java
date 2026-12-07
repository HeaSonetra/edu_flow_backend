package com.school.api.entity;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "teacher_classes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherClassMapping {

    @EmbeddedId
    private TeacherClassId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("teacherId")
    @JoinColumn(name = "teacher_id")
    private Teacher teacher;

    @ManyToOne(fetch = FetchType.EAGER)
    @MapsId("classId")
    @JoinColumn(name = "class_id")
    private SchoolClass schoolClass;

    @Column(name = "subject")
    private String subject;

    @Column(name = "day_of_week", length = 20)
    private String dayOfWeek;

    @Column(name = "schedule_time")
    private String scheduleTime;

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeacherClassId implements Serializable {
        private UUID teacherId;
        private UUID classId;
    }
}
