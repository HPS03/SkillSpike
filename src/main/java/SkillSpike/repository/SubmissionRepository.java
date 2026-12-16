package SkillSpike.repository;

import SkillSpike.dto.SubmissionDtos.SubmissionSummary;
import SkillSpike.entity.Submission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    String SUMMARY = """
            select new SkillSpike.dto.SubmissionDtos$SubmissionSummary(
                s.id, p.id, p.slug, p.title, s.language, s.status, s.runtime, s.memory,
                s.passedTests, s.totalTests, s.submittedAt)
            from Submission s join s.problem p
            """;

    @Query(value = SUMMARY + " where s.user.id = :userId order by s.submittedAt desc",
            countQuery = "select count(s) from Submission s where s.user.id = :userId")
    Page<SubmissionSummary> findSummariesByUser(@Param("userId") Long userId, Pageable pageable);

    @Query(value = SUMMARY + " where s.user.id = :userId and p.id = :problemId order by s.submittedAt desc",
            countQuery = "select count(s) from Submission s where s.user.id = :userId and s.problem.id = :problemId")
    Page<SubmissionSummary> findSummariesByUserAndProblem(@Param("userId") Long userId,
                                                         @Param("problemId") Long problemId,
                                                         Pageable pageable);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, Submission.Status status);

    @Query("select s.submittedAt from Submission s where s.user.id = :userId and s.submittedAt >= :since")
    List<Instant> findSubmissionTimesSince(@Param("userId") Long userId, @Param("since") Instant since);

    @Modifying
    @Query("delete from Submission s where s.problem.id = :problemId")
    void deleteByProblemId(@Param("problemId") Long problemId);

    @Modifying
    @Query("delete from Submission s where s.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
