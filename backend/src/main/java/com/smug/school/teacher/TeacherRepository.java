package com.smug.school.teacher;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    @EntityGraph(attributePaths = {"subject"})
    @Query("""
            SELECT t FROM Teacher t
            WHERE (:subjectId IS NULL OR t.subject.id = :subjectId)
            """)
    Page<Teacher> findByFilters(@Param("subjectId") Long subjectId, Pageable pageable);

    @EntityGraph(attributePaths = {"subject"})
    Optional<Teacher> findWithSubjectById(Long id);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByEmail(String email);

    @Query(value = "SELECT COUNT(*) > 0 FROM teaching_assignments WHERE teacher_id = :teacherId", nativeQuery = true)
    boolean hasTeachingAssignments(@Param("teacherId") Long teacherId);
}
