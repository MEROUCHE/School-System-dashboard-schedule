package com.smug.school.schoolclass;

import com.smug.school.academicyear.AcademicYear;
import com.smug.school.level.Level;
import com.smug.school.stream.Stream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SchoolClassRepository extends JpaRepository<SchoolClass, Long> {

    @EntityGraph(attributePaths = {"level", "stream", "academicYear", "homeRoom"})
    @Query("""
            SELECT sc FROM SchoolClass sc
            WHERE (:academicYearId IS NULL OR sc.academicYear.id = :academicYearId)
              AND (:levelId IS NULL OR sc.level.id = :levelId)
              AND (:streamId IS NULL OR sc.stream.id = :streamId)
            """)
    Page<SchoolClass> findByFilters(@Param("academicYearId") Long academicYearId,
                                    @Param("levelId") Long levelId,
                                    @Param("streamId") Long streamId,
                                    Pageable pageable);

    @EntityGraph(attributePaths = {"level", "stream", "academicYear", "homeRoom"})
    Optional<SchoolClass> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"level", "stream", "academicYear", "homeRoom"})
    List<SchoolClass> findByAcademicYearIdOrderByNameAsc(Long academicYearId);

    boolean existsByAcademicYearIdAndName(Long academicYearId, String name);

    boolean existsByAcademicYearIdAndNameAndIdNot(Long academicYearId, String name, Long id);

    // Used by other services to check referential integrity
    boolean existsByLevelId(Long levelId);

    boolean existsByStreamId(Long streamId);

    boolean existsByAcademicYearId(Long academicYearId);

    boolean existsByHomeRoomId(Long homeRoomId);
}
