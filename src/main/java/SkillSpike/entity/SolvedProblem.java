package SkillSpike.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** One row per (user, problem) the user has solved. Keeps dashboard queries cheap. */
@Entity
@Table(name = "solved_problems", uniqueConstraints = {
        @UniqueConstraint(name = "uk_solved_user_problem", columnNames = {"user_id", "problem_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolvedProblem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private Problem problem;

    @Column(name = "solved_at", nullable = false)
    private Instant solvedAt;
}
