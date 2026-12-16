package SkillSpike.repository;

import SkillSpike.entity.Room;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    @EntityGraph(attributePaths = {"problem", "owner"})
    Optional<Room> findByCode(String code);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = {"problem", "owner"})
    List<Room> findTop20ByOwnerIdOrderByUpdatedAtDesc(Long ownerId);

    @Modifying
    @Query("update Room r set r.content = :content, r.language = :language, r.updatedAt = :now where r.code = :code")
    int updateContent(@Param("code") String code, @Param("content") String content, @Param("language") String language,
                      @Param("now") Instant now);

    @Modifying
    @Query("update Room r set r.problem = null where r.problem.id = :problemId")
    void detachProblem(@Param("problemId") Long problemId);

    @Modifying
    @Query("delete from Room r where r.owner.id = :userId")
    void deleteByOwnerId(@Param("userId") Long userId);
}
