package SkillSpike.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "submissions", indexes = {
        @Index(name = "idx_sub_user_time", columnList = "user_id, submitted_at"),
        @Index(name = "idx_sub_user_problem", columnList = "user_id, problem_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private Problem problem;

    @Column(nullable = false, length = 200_000)
    private String code;

    @Column(nullable = false, length = 20)
    private String language;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Status status;

    /** Max runtime across test cases, in milliseconds. */
    private Long runtime;

    /** Peak memory, in kilobytes (approximate). */
    private Long memory;

    @Column(name = "passed_tests")
    private Integer passedTests;

    @Column(name = "total_tests")
    private Integer totalTests;

    /** Compiler output or runtime error message (trimmed). */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /** Details of the first failing test — only filled in when that test is a sample test. */
    @Column(name = "failed_input", columnDefinition = "TEXT")
    private String failedInput;

    @Column(name = "failed_expected", columnDefinition = "TEXT")
    private String failedExpected;

    @Column(name = "failed_actual", columnDefinition = "TEXT")
    private String failedActual;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @PrePersist
    void onCreate() {
        if (submittedAt == null) submittedAt = Instant.now();
    }

    public enum Status {
        PENDING,
        ACCEPTED,
        WRONG_ANSWER,
        TIME_LIMIT_EXCEEDED,
        MEMORY_LIMIT_EXCEEDED,
        RUNTIME_ERROR,
        COMPILATION_ERROR
    }
}
