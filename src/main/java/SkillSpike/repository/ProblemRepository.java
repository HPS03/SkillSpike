package SkillSpike.repository;

import SkillSpike.dto.ProblemDtos.ProblemSummary;
import SkillSpike.entity.Problem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    Optional<Problem> findByTitle(String title);

    Optional<Problem> findBySlug(String slug);

    boolean existsBySlug(String slug);

    /** Lightweight list query: selects only the columns the list page needs. */
    @Query(value = """
            select new SkillSpike.dto.ProblemDtos$ProblemSummary(
                p.id, p.slug, p.title, p.difficulty, p.category, p.submissionCount, p.acceptedCount)
            from Problem p
            where (:difficulty is null or p.difficulty = :difficulty)
              and (:category is null or p.category = :category)
              and (:search is null or lower(p.title) like :search)
            """,
            countQuery = """
            select count(p) from Problem p
            where (:difficulty is null or p.difficulty = :difficulty)
              and (:category is null or p.category = :category)
              and (:search is null or lower(p.title) like :search)
            """)
    Page<ProblemSummary> search(@Param("difficulty") Problem.Difficulty difficulty,
                                @Param("category") String category,
                                @Param("search") String search,
                                Pageable pageable);

    @Query("select distinct p.category from Problem p order by p.category")
    List<String> findCategories();

    @Query("select p.difficulty, count(p) from Problem p group by p.difficulty")
    List<Object[]> countByDifficulty();

    @Query("select p.category, count(p) from Problem p group by p.category")
    List<Object[]> countByCategory();

    @Modifying
    @Query("update Problem p set p.submissionCount = p.submissionCount + 1, "
            + "p.acceptedCount = p.acceptedCount + :accepted where p.id = :id")
    void incrementCounters(@Param("id") Long id, @Param("accepted") long accepted);
}
