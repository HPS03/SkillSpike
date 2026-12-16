package SkillSpike.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "test_cases", indexes = {
        @Index(name = "idx_testcase_problem", columnList = "problem_id, order_index")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private Problem problem;

    /** Length above 64 KB makes Hibernate use MEDIUMTEXT on MySQL (plain TEXT is too small for big tests). */
    @Column(nullable = false, length = 4_000_000)
    private String input;

    @Column(name = "expected_output", nullable = false, length = 4_000_000)
    private String expectedOutput;

    /** Sample tests are shown to users as examples; hidden tests are never exposed. */
    @Column(nullable = false)
    private boolean sample;

    /** Optional explanation shown under a sample example. */
    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "order_index", nullable = false)
    @Builder.Default
    private int orderIndex = 0;
}
