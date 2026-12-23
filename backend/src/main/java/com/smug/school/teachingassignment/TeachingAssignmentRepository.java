package com.smug.school.teachingassignment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TeachingAssignmentRepository extends JpaRepository<TeachingAssignment, Long> {

    @EntityGraph(attributePaths = {"teacher", "schoolClass", "schoolClass.academicYear", "subject"})
    @Query("""
            SELECT ta FROM TeachingAssignment ta
            WHERE (:classId IS NULL OR ta.schoolClass.id = :classId)
              AND (:teacherId IS NULL OR ta.teacher.id = :teacherId)
            """)
    Page<TeachingAssignment> findByFilters(
            @Param("classId") Long classId,
            @Param("teacherId") Long teacherId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"teacher", "schoolClass", "schoolClass.academicYear", "subject"})
    Optional<TeachingAssignment> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"teacher", "subject"})
    List<TeachingAssignment> findBySchoolClassId(Long classId);

    @EntityGraph(attributePaths = {"teacher", "schoolClass", "schoolClass.academicYear", "subject"})
    List<TeachingAssignment> findByTeacherIdOrderBySchoolClassAcademicYearStartDateDescSchoolClassNameAsc(Long teacherId);

    @Query("""
            SELECT ta.teacher.id,
                   COUNT(DISTINCT ta.schoolClass.id),
                   COALESCE(SUM(c.weeklyHours), 0)
            FROM TeachingAssignment ta
            LEFT JOIN Curriculum c
                   ON c.level.id = ta.schoolClass.level.id
                  AND c.stream.id = ta.schoolClass.stream.id
                  AND c.subject.id = ta.subject.id
            WHERE ta.teacher.id IN :teacherIds
              AND ta.schoolClass.academicYear.id = :academicYearId
            GROUP BY ta.teacher.id
            """)
    List<Object[]> findTeacherLoadsByAcademicYear(
            @Param("teacherIds") Collection<Long> teacherIds,
            @Param("academicYearId") Long academicYearId
    );

    @EntityGraph(attributePaths = {"schoolClass", "subject"})
    @Query("""
            SELECT ta FROM TeachingAssignment ta
            WHERE ta.schoolClass.academicYear.id = :academicYearId
            """)
    List<TeachingAssignment> findByAcademicYearId(@Param("academicYearId") Long academicYearId);

    boolean existsBySchoolClassIdAndSubjectId(Long classId, Long subjectId);

    boolean existsBySchoolClassIdAndSubjectIdAndIdNot(Long classId, Long subjectId, Long id);

    boolean existsByTeacherId(Long teacherId);

    boolean existsBySchoolClassId(Long classId);

    boolean existsBySubjectId(Long subjectId);
}
