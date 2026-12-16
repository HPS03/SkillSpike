package SkillSpike.repository;

import SkillSpike.entity.SolvedProblem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface SolvedProblemRepository extends JpaRepository<SolvedProblem, Long> {

    boolean existsByUserIdAndProblemId(Long userId, Long problemId);

    long countByUserId(Long userId);

    @Query("select s.problem.id from SolvedProblem s where s.user.id = :userId")
    Set<Long> findProblemIdsByUser(@Param("userId") Long userId);

    @Query("select p.difficulty, count(s) from SolvedProblem s join s.problem p "
            + "where s.user.id = :userId group by p.difficulty")
    List<Object[]> countByDifficulty(@Param("userId") Long userId);

    @Query("select p.category, count(s) from SolvedProblem s join s.problem p "
            + "where s.user.id = :userId group by p.category")
    List<Object[]> countByCategory(@Param("userId") Long userId);

    @Modifying
    @Query("delete from SolvedProblem s where s.problem.id = :problemId")
    void deleteByProblemId(@Param("problemId") Long problemId);

    @Modifying
    @Query("delete from SolvedProblem s where s.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
