package com.smug.school.curriculum;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CurriculumRepository extends JpaRepository<Curriculum, Long> {

    @EntityGraph(attributePaths = {"level", "stream", "subject"})
    @Query("""
            SELECT c FROM Curriculum c
            WHERE (:levelId IS NULL OR c.level.id = :levelId)
              AND (:streamId IS NULL OR c.stream.id = :streamId)
            """)
    Page<Curriculum> findByFilters(
            @Param("levelId") Long levelId,
            @Param("streamId") Long streamId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"level", "stream", "subject"})
    Optional<Curriculum> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"subject"})
    List<Curriculum> findByLevelIdAndStreamIdOrderBySubjectNameAsc(Long levelId, Long streamId);

    boolean existsByLevelIdAndStreamIdAndSubjectId(Long levelId, Long streamId, Long subjectId);

    boolean existsByLevelIdAndStreamIdAndSubjectIdAndIdNot(Long levelId, Long streamId, Long subjectId, Long id);

    boolean existsByLevelId(Long levelId);

    boolean existsByStreamId(Long streamId);

    boolean existsBySubjectId(Long subjectId);
}
