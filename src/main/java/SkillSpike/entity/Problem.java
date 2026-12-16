package SkillSpike.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "problems", indexes = {
        @Index(name = "idx_problem_difficulty", columnList = "difficulty"),
        @Index(name = "idx_problem_category", columnList = "category")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Problem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String title;

    /** URL-friendly id, e.g. "two-sum". */
    @Column(nullable = false, unique = true, length = 160)
    private String slug;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Difficulty difficulty;

    /** Topic such as "Arrays", "Strings", "Dynamic Programming". */
    @Column(nullable = false, length = 60)
    private String category;

    @Column(columnDefinition = "TEXT")
    private String constraints;

    @Column(name = "input_format", columnDefinition = "TEXT")
    private String inputFormat;

    @Column(name = "output_format", columnDefinition = "TEXT")
    private String outputFormat;

    /** Java starter code. */
    @Column(name = "starter_code", columnDefinition = "TEXT")
    private String starterCode;

    /** Starters for other languages as a JSON object, e.g. {"python": "...", "cpp": "..."}. Optional. */
    @Column(name = "starter_codes_json", length = 100_000)
    private String starterCodesJson;

    @Column(name = "time_limit_ms", nullable = false)
    @Builder.Default
    private int timeLimitMs = 2000;

    @Column(name = "memory_limit_mb", nullable = false)
    @Builder.Default
    private int memoryLimitMb = 256;

    /** Denormalised counters so the problem list never has to aggregate submissions. */
    @Column(name = "submission_count", nullable = false)
    @Builder.Default
    private long submissionCount = 0;

    @Column(name = "accepted_count", nullable = false)
    @Builder.Default
    private long acceptedCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public enum Difficulty {
        EASY,
        MEDIUM,
        HARD
    }
}
