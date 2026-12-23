package com.smug.school.enrollment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    @EntityGraph(attributePaths = {"student", "schoolClass", "schoolClass.academicYear"})
    @Query("""
            SELECT e FROM Enrollment e
            WHERE (:classId IS NULL OR e.schoolClass.id = :classId)
              AND (:studentId IS NULL OR e.student.id = :studentId)
            """)
    Page<Enrollment> findByClassAndStudent(
            @Param("classId") Long classId,
            @Param("studentId") Long studentId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"student", "schoolClass", "schoolClass.academicYear"})
    @Query("""
            SELECT e FROM Enrollment e
            WHERE (:classId IS NULL OR e.schoolClass.id = :classId)
              AND (:studentId IS NULL OR e.student.id = :studentId)
              AND e.status = :status
            """)
    Page<Enrollment> findByClassAndStudentAndStatus(
            @Param("classId") Long classId,
            @Param("studentId") Long studentId,
            @Param("status") EnrollmentStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"student", "schoolClass", "schoolClass.academicYear"})
    Optional<Enrollment> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"student", "schoolClass", "schoolClass.academicYear"})
    List<Enrollment> findByStudentIdOrderBySchoolClassAcademicYearStartDateDesc(Long studentId);

    @EntityGraph(attributePaths = {"student"})
    List<Enrollment> findBySchoolClassIdAndStatusOrderByStudentLastNameAscStudentFirstNameAsc(
            Long classId,
            EnrollmentStatus status
    );

    @EntityGraph(attributePaths = {"student", "schoolClass", "schoolClass.academicYear"})
    @Query("""
            SELECT e FROM Enrollment e
            WHERE e.student.id IN :studentIds
              AND e.status = :status
              AND (:academicYearId IS NULL OR e.schoolClass.academicYear.id = :academicYearId)
            ORDER BY e.schoolClass.academicYear.startDate DESC, e.id DESC
            """)
    List<Enrollment> findByStudentIdsAndStatusAndOptionalAcademicYear(
            @Param("studentIds") Collection<Long> studentIds,
            @Param("status") EnrollmentStatus status,
            @Param("academicYearId") Long academicYearId
    );

    boolean existsByStudentIdAndSchoolClassId(Long studentId, Long classId);

    boolean existsByStudentIdAndSchoolClassIdAndIdNot(Long studentId, Long classId, Long id);

    boolean existsByStudentIdAndSchoolClassAcademicYearIdAndStatus(
            Long studentId,
            Long academicYearId,
            EnrollmentStatus status
    );

    boolean existsByStudentIdAndSchoolClassAcademicYearIdAndStatusAndIdNot(
            Long studentId,
            Long academicYearId,
            EnrollmentStatus status,
            Long id
    );

    long countBySchoolClassIdAndStatus(Long classId, EnrollmentStatus status);

    long countBySchoolClassIdAndStatusAndIdNot(Long classId, EnrollmentStatus status, Long id);

    boolean existsByStudentId(Long studentId);

    boolean existsBySchoolClassId(Long classId);
}
