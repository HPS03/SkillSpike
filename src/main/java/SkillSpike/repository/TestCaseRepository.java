package SkillSpike.repository;

import SkillSpike.entity.TestCase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TestCaseRepository extends JpaRepository<TestCase, Long> {

    List<TestCase> findByProblemIdOrderByOrderIndexAscIdAsc(Long problemId);

    List<TestCase> findByProblemIdAndSampleTrueOrderByOrderIndexAscIdAsc(Long problemId);

    long countByProblemId(Long problemId);

    @Modifying
    @Query("delete from TestCase t where t.problem.id = :problemId")
    void deleteByProblemId(@Param("problemId") Long problemId);
}
